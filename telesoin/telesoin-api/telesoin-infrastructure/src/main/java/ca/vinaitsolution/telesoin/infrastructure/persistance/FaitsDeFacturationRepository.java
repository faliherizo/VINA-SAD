package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.servicerendu.ModeDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.NatureDeRealisation;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Les lectures du rapprochement des factures de prestataire (critère 9.1, ADR-0067; US-616; ADR-0229, ADR-0259),
 * consommées par {@link FaitsDeFacturationJpa} seul, en HQL portable.
 *
 * <p>La version en vigueur d'un service rendu — la première, ou la dernière correction approuvée — n'est plus choisie
 * par un {@code distinct on} propre à PostgreSQL : c'est la version qui vaut et qu'aucune version plus récente qui vaut
 * ne suit ({@code not exists} corrélé), ce que les deux SGBD lisent de même.
 */
public interface FaitsDeFacturationRepository extends Repository<VersionDuServiceRenduJpa, UUID> {

    /** Ce que le rapprochement lit d'un prestataire : son établissement, lui, et la période des services réalisés. */
    record Prestataire(String etablissement, UUID partenaire, Instant du, Instant jusquA) {
    }

    record UsagerLu(String nam, UUID identifiant) {
    }

    record ServiceLu(UUID identifiant, String code, String codeExterne) {
    }

    record CouvertureLue(UUID service, LocalDate debut, LocalDate fin) {
    }

    record AutorisationLue(UUID usager, UUID service, Instant confieLe, Instant termineLe) {
    }

    /** Un service réalisé à sa version en vigueur, et s'il l'a été par le prestataire qui facture. */
    record RealiseLu(UUID usager, UUID service, Instant debut, int dureeMinutes, boolean parLePrestataire) {
    }

    record LigneFactureeLue(String nam, LocalDate jour, String service) {
    }

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.FaitsDeFacturationRepository$UsagerLu(
                   u.nam, u.identifiant)
              from UsagerJpa u
             where u.etablissement = :etablissement and u.nam in :nams
            """)
    List<UsagerLu> usagers(@Param("etablissement") String etablissement, @Param("nams") Collection<String> nams);

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.FaitsDeFacturationRepository$ServiceLu(
                   v.id, v.code, v.codeExterne)
              from ValeurReferentielJpa v
             where v.etablissement = :etablissement and v.typeCle = 'service-offert'
            """)
    List<ServiceLu> services(@Param("etablissement") String etablissement);

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.FaitsDeFacturationRepository$CouvertureLue(
                   s.service, e.debut, e.fin)
              from EntenteDePartenariatJpa e
              join ServiceDEntenteJpa s on s.entente = e.identifiant
             where e.etablissement = :#{#prestataire.etablissement()}
               and e.partenaire = :#{#prestataire.partenaire()}
            """)
    List<CouvertureLue> couvertures(@Param("prestataire") Prestataire prestataire);

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.FaitsDeFacturationRepository$AutorisationLue(
                   m.usager, m.service, m.confieLe, m.termineLe)
              from MandatJpa m
             where m.etablissement = :#{#prestataire.etablissement()}
               and m.partenaire = :#{#prestataire.partenaire()}
            """)
    List<AutorisationLue> autorisations(@Param("prestataire") Prestataire prestataire);

    /**
     * Les services de ces usagers réalisés — au moins en partie — dans la période, à leur version en vigueur. Qui l'a
     * rendu : le prestataire qui facture si sa déclaration y est rattachée, ou si un compte qui lui était rattaché à la
     * première confirmation l'a rendu — son auteur, quand le mécanisme est celui de la personne qui rend le service, ou
     * un participant assigné à l'occurrence. La première version dit qui a rendu le service; une correction approuvée en
     * change le contenu, pas l'auteur de la prestation.
     */
    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.FaitsDeFacturationRepository$RealiseLu(
                   v.usagerId, v.serviceValeurId, v.debut, coalesce(v.dureeMinutes, 0),
                   case when exists (select 1 from RattachementDeServiceDeclareJpa r
                                     join ServiceDeclareJpa d on d.identifiant = r.service
                                     where r.serviceRendu = v.serviceRenduId
                                       and d.partenaire = :#{#prestataire.partenaire()})
                          or exists (select 1 from VersionDuServiceRenduJpa p
                                     join ServiceRenduJpa s on s.identifiant = p.serviceRenduId
                                     join CompteDePartenaireJpa c on c.etablissement = p.etablissement
                                          and c.partenaire = :#{#prestataire.partenaire()}
                                          and c.rattacheLe <= p.signeeA
                                          and (c.retireLe is null or c.retireLe > p.signeeA)
                                     where p.serviceRenduId = v.serviceRenduId and p.numero = 1
                                       and (c.compte = p.auteur and p.mecanisme in :mecanismes
                                            or c.compte in (select o.intervenant from ParticipantDOccurrenceJpa o
                                                            where o.occurrence = s.occurrenceId)))
                        then true else false end)
              from VersionDuServiceRenduJpa v
             where v.etablissement = :#{#prestataire.etablissement()} and v.usagerId in :usagers
               and (v.numero = 1 or exists (select 1 from DecisionSurCorrectionJpa c
                                            where c.versionId = v.identifiant and c.approuvee))
               and not exists (select 1 from VersionDuServiceRenduJpa w
                               where w.serviceRenduId = v.serviceRenduId and w.numero > v.numero
                                 and exists (select 1 from DecisionSurCorrectionJpa c
                                             where c.versionId = w.identifiant and c.approuvee))
               and v.nature in :realisees and v.debut >= :#{#prestataire.du()}
               and v.debut < :#{#prestataire.jusquA()}
             order by cast(v.serviceRenduId as String)
            """)
    List<RealiseLu> realises(@Param("prestataire") Prestataire prestataire, @Param("usagers") Collection<UUID> usagers,
                             @Param("realisees") Collection<NatureDeRealisation> realisees,
                             @Param("mecanismes") Collection<ModeDeConfirmation> mecanismes);

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.FaitsDeFacturationRepository$LigneFactureeLue(
                   l.nam, l.jour, l.service)
              from LigneDeFactureJpa l
              join FactureDePrestataireJpa f on f.identifiant = l.facture
             where f.etablissement = :#{#prestataire.etablissement()}
               and f.partenaire = :#{#prestataire.partenaire()}
            """)
    List<LigneFactureeLue> dejaFactures(@Param("prestataire") Prestataire prestataire);
}
