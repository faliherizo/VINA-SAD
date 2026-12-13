package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Les lectures des demandes pour les rapports et les indicateurs d'attente (critères 2.3, 2.5 et 11.2; addenda 1, Q33;
 * ADR-0029, ADR-0175; ADR-0229) : chaque jalon est le premier événement de sa nature à l'historique, lu par une
 * sous-requête corrélée ({@code min}); le libellé d'une valeur est son libellé français, sinon son code. Consommé par
 * {@link DelaisDesDemandesJpa}, {@link DetailDesDelaisDesDemandesJpa} et {@link FaitsDesDemandesEnAttenteJpa} seuls.
 *
 * <p>Tout se lit en JPQL, sans fonction propre à un SGBD : moyennes, médianes, percentiles et priorités se calculent
 * ensuite en Java, à l'identique sur PostgreSQL et SQL Server. Une égalité d'instant se départage par la forme
 * textuelle de l'identifiant, dont l'ordre est le même sur les deux SGBD.
 */
public interface DemandesDesRapportsRepository extends Repository<DemandeDeServiceJpa, UUID> {

    /** L'établissement, la période de réception (ou sa fin seule) et le territoire du portefeuille, vide pour tous. */
    record Periode(String etablissement, Instant debut, Instant fin, String territoire) {
    }

    /**
     * Un jalon : sa nature d'événement, l'exigence d'un « après » (une assignation à quelqu'un), la nature d'état
     * atteinte (vide si indifférente).
     */
    record Jalon(String nature, boolean exigeApres, String natureEtat) {
    }

    /** La ligne du rapport que le détail ouvre : service et territoire tels qu'affichés, portée d'équipe. */
    record LigneVisee(String service, String territoire, boolean limitee, List<UUID> equipes) {
    }

    record DemandeEtSesJalons(String service, String territoire, Instant recueA, Instant assignation,
                              Instant premiereIntervention, Instant priseEnCharge) {
    }

    record DemandeEtSonJalon(UUID identifiant, UUID usager, UUID equipe, Instant recueA, Instant jalonA) {
    }

    record FaitLu(UUID identifiant, UUID usager, UUID equipe, Instant recueA, UUID programme, String programmeAffiche,
                  UUID service, String serviceAffiche, UUID prioriteCourante, Instant premierServiceA, Instant closeA,
                  boolean inscrite) {
    }

    record PriorisationLue(UUID demande, Instant survenueA, int rang, String avant, String apres) {
    }

    record ValeurAffichee(UUID valeur, String affichee) {
    }

    /** Les demandes reçues sur la période, chacune avec le premier de ses trois jalons. */
    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.DemandesDesRapportsRepository$DemandeEtSesJalons(
                   coalesce(value(l), v.code), coalesce(d.codeTerritoire, ''), d.recueA,
                   (select min(e.survenueA) from EvenementDeDemandeJpa e where e.demandeId = d.identifiant
                       and e.nature = 'ASSIGNATION' and e.apres is not null),
                   (select min(e.survenueA) from EvenementDeDemandeJpa e where e.demandeId = d.identifiant
                       and e.nature = 'PREMIERE_INTERVENTION'),
                   (select min(e.survenueA) from EvenementDeDemandeJpa e where e.demandeId = d.identifiant
                       and e.nature = 'TRANSITION' and e.natureEtat = 'EN_COURS'))
              from DemandeDeServiceJpa d
              join ValeurReferentielJpa v on v.id = d.serviceValeurId
              left join v.libelles l on key(l) = 'fr-CA'
             where d.etablissement = :#{#periode.etablissement()}
               and d.recueA >= :#{#periode.debut()} and d.recueA < :#{#periode.fin()}
               and (:#{#periode.territoire()} = '' or d.codeTerritoire = :#{#periode.territoire()})
             order by d.recueA, cast(d.identifiant as String)
            """)
    List<DemandeEtSesJalons> delais(@Param("periode") Periode periode);

    /** Les demandes d'une ligne du rapport des délais qui ont atteint le jalon, avec son instant. */
    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.DemandesDesRapportsRepository$DemandeEtSonJalon(
                   d.identifiant, d.usagerId, d.equipeId, d.recueA,
                   (select min(e.survenueA) from EvenementDeDemandeJpa e where e.demandeId = d.identifiant
                       and e.nature = :#{#jalon.nature()} and (:#{#jalon.exigeApres()} = false or e.apres is not null)
                       and (:#{#jalon.natureEtat()} = '' or e.natureEtat = :#{#jalon.natureEtat()})))
              from DemandeDeServiceJpa d
              join ValeurReferentielJpa v on v.id = d.serviceValeurId
              left join v.libelles l on key(l) = 'fr-CA'
             where d.etablissement = :#{#periode.etablissement()}
               and d.recueA >= :#{#periode.debut()} and d.recueA < :#{#periode.fin()}
               and (:#{#periode.territoire()} = '' or d.codeTerritoire = :#{#periode.territoire()})
               and coalesce(value(l), v.code) = :#{#ligne.service()}
               and coalesce(d.codeTerritoire, '') = :#{#ligne.territoire()}
               and (:#{#ligne.limitee()} = false or d.equipeId in :#{#ligne.equipes()})
               and exists (select 1 from EvenementDeDemandeJpa e where e.demandeId = d.identifiant
                       and e.nature = :#{#jalon.nature()} and (:#{#jalon.exigeApres()} = false or e.apres is not null)
                       and (:#{#jalon.natureEtat()} = '' or e.natureEtat = :#{#jalon.natureEtat()}))
             order by d.recueA, cast(d.identifiant as String)
            """)
    List<DemandeEtSonJalon> detailDesDelais(@Param("periode") Periode periode, @Param("ligne") LigneVisee ligne,
                                            @Param("jalon") Jalon jalon, Limit plafond);

    /**
     * Les demandes reçues avant la fin de la période et encore en attente d'un premier service à son début : premier
     * service rendu pendant la période, ou pas encore rendu et demande non close avant la période.
     */
    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.DemandesDesRapportsRepository$FaitLu(
                   d.identifiant, d.usagerId, d.equipeId, d.recueA,
                   vp.id, coalesce(value(lp), vp.code), vs.id, coalesce(value(ls), vs.code), d.prioriteValeurId,
                   (select min(e.survenueA) from EvenementDeDemandeJpa e where e.demandeId = d.identifiant
                       and e.nature = 'PREMIERE_INTERVENTION'),
                   (select min(e.survenueA) from EvenementDeDemandeJpa e where e.demandeId = d.identifiant
                       and e.nature = 'TRANSITION' and e.natureEtat in ('FERMEE', 'REFUSEE', 'ANNULEE')),
                   case when exists (select 1 from InscriptionEnListeDAttenteJpa i where i.demandeId = d.identifiant
                       and i.inscriteA < :#{#periode.fin()}
                       and (i.sortieA is null or i.sortieA >= :#{#periode.fin()})) then true else false end)
              from DemandeDeServiceJpa d
              join ValeurReferentielJpa vs on vs.id = d.serviceValeurId
              left join vs.libelles ls on key(ls) = 'fr-CA'
              left join ValeurReferentielJpa vp on vp.id = d.programmeValeurId
              left join vp.libelles lp on key(lp) = 'fr-CA'
             where d.etablissement = :#{#periode.etablissement()} and d.recueA < :#{#periode.fin()}
               and (:#{#periode.territoire()} = '' or d.codeTerritoire = :#{#periode.territoire()})
               and not exists (select 1 from EvenementDeDemandeJpa e where e.demandeId = d.identifiant
                       and e.nature = 'PREMIERE_INTERVENTION' and e.survenueA < :#{#periode.debut()})
               and (exists (select 1 from EvenementDeDemandeJpa e where e.demandeId = d.identifiant
                       and e.nature = 'PREMIERE_INTERVENTION')
                    or not exists (select 1 from EvenementDeDemandeJpa e where e.demandeId = d.identifiant
                       and e.nature = 'TRANSITION' and e.natureEtat in ('FERMEE', 'REFUSEE', 'ANNULEE')
                       and e.survenueA < :#{#periode.debut()}))
             order by d.recueA, cast(d.identifiant as String)
            """)
    List<FaitLu> faitsDeLAttente(@Param("periode") Periode periode);

    /** Les priorisations des demandes reçues avant la fin de la période, dans le territoire du portefeuille. */
    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.DemandesDesRapportsRepository$PriorisationLue(
                   e.demandeId, e.survenueA, e.rang, e.avant, e.apres)
              from EvenementDeDemandeJpa e
             where e.etablissement = :#{#periode.etablissement()} and e.nature = 'PRIORISATION'
               and e.demandeId in (select d.identifiant from DemandeDeServiceJpa d
                   where d.etablissement = :#{#periode.etablissement()} and d.recueA < :#{#periode.fin()}
                     and (:#{#periode.territoire()} = '' or d.codeTerritoire = :#{#periode.territoire()}))
            """)
    List<PriorisationLue> priorisations(@Param("periode") Periode periode);

    /** Ces valeurs de référentiel, chacune avec son libellé français, sinon son code. */
    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.DemandesDesRapportsRepository$ValeurAffichee(
                   v.id, coalesce(value(l), v.code))
              from ValeurReferentielJpa v
              left join v.libelles l on key(l) = 'fr-CA'
             where v.id in :valeurs
            """)
    List<ValeurAffichee> affichees(@Param("valeurs") Collection<UUID> valeurs);
}
