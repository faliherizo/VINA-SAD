package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Les lectures du détail des indicateurs (critère 11.2, US-618, ADR-0220; ADR-0229), une par source : mêmes faits et
 * mêmes jointures que l'agrégat de chaque rapport ({@code RapportRepository}), pour que la liste redonne le nombre de
 * la ligne. Consommé par les sources {@code Detail…Jpa} seules.
 *
 * <p>Les attributs énumérés se lisent et se comparent sous leur texte en base ({@code cast(… as String)}), comme
 * l'adaptateur JDBC qu'elles remplacent : une valeur de la ligne qui ne nomme aucune constante ne désigne rien, et une
 * ligne ancienne ne fait pas échouer la lecture.
 *
 * <p>Chaque lecture est rangée par son instant, puis par la forme textuelle de l'identifiant : cet ordre-là est le même
 * sur les deux SGBD (SQL Server range un {@code uniqueidentifier} dans un ordre d'octets qui lui est propre), si bien
 * que le plafond tronque la même liste partout.
 */
public interface DetailDesIndicateursRepository extends Repository<AlerteJpa, UUID> {

    /** Établissement, période, portée d'équipe (une liste jamais vide, {@link ClauseInJamaisVide}). */
    record Cadre(String etablissement, Instant debut, Instant fin, boolean limitee, List<UUID> equipes) {
    }

    /** L'équipe de l'épisode (aucune si {@code sansEquipe}) et le code du type d'intervention de la ligne. */
    record ActiviteVisee(boolean sansEquipe, UUID equipe, String type) {
    }

    record InterventionLue(UUID identifiant, UUID usager, UUID equipe, Instant realiseeA, int dureeMinutes) {
    }

    record OccurrenceLue(UUID identifiant, UUID usager, UUID equipe, String parametre, Instant echeance,
                         String statut) {
    }

    record ExecutionLue(UUID identifiant, Instant survenuA, String auteur, boolean reussi, long dureeMillisecondes,
                        String provenance) {
    }

    record AlerteLue(UUID identifiant, UUID usager, UUID equipe, Instant genereeA, String etat,
                     Instant priseEnChargeA, boolean fauxPositif) {
    }

    record AppareilLu(String numeroDeSerie, String modele, Instant entreEnParcA, UUID usagerCourant,
                      int reattributions) {
    }

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.DetailDesIndicateursRepository$InterventionLue(
                   n.identifiant, n.usagerId, e.equipeId, n.realiseeA, n.dureeMinutes)
              from NoteInterventionJpa n
              join EpisodeSuiviJpa e on e.usagerId = n.usagerId and e.etablissement = n.etablissement
              join ValeurReferentielJpa v on v.id = n.typeValeurId
             where n.etablissement = :#{#cadre.etablissement()}
               and n.realiseeA >= :#{#cadre.debut()} and n.realiseeA < :#{#cadre.fin()}
               and ((:#{#visee.sansEquipe()} = true and e.equipeId is null)
                    or (:#{#visee.sansEquipe()} = false and e.equipeId = :#{#visee.equipe()}))
               and v.code = :#{#visee.type()}
               and (:#{#cadre.limitee()} = false or e.equipeId in :#{#cadre.equipes()})
             order by n.realiseeA, cast(n.identifiant as String)
            """)
    List<InterventionLue> activiteClinique(@Param("cadre") Cadre cadre, @Param("visee") ActiviteVisee visee,
                                           Limit plafond);

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.DetailDesIndicateursRepository$OccurrenceLue(
                   o.id, o.usagerId, e.equipeId, cast(o.parametre as String), o.echeance, cast(o.statut as String))
              from MesureAttendueJpa o
              join EpisodeSuiviJpa e on e.usagerId = o.usagerId and e.etablissement = o.etablissement
             where o.etablissement = :#{#cadre.etablissement()}
               and o.echeance >= :#{#cadre.debut()} and o.echeance < :#{#cadre.fin()}
               and coalesce(e.codeProtocole, '') = :protocole
               and (:#{#cadre.limitee()} = false or e.equipeId in :#{#cadre.equipes()})
             order by o.echeance, cast(o.id as String)
            """)
    List<OccurrenceLue> adhesion(@Param("cadre") Cadre cadre, @Param("protocole") String protocole, Limit plafond);

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.DetailDesIndicateursRepository$ExecutionLue(
                   j.id, j.survenuA, j.auteur, j.reussi, j.dureeMillisecondes, j.provenance)
              from EntreeJournalJpa j
             where j.etablissement = :#{#cadre.etablissement()}
               and j.survenuA >= :#{#cadre.debut()} and j.survenuA < :#{#cadre.fin()}
               and cast(j.acte as String) = :acte
             order by j.survenuA, cast(j.id as String)
            """)
    List<ExecutionLue> utilisation(@Param("cadre") Cadre cadre, @Param("acte") String acte, Limit plafond);

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.DetailDesIndicateursRepository$AlerteLue(
                   a.id, a.usagerId, a.equipeId, a.genereeA, cast(a.etat as String), a.priseEnChargeA, a.fauxPositif)
              from AlerteJpa a
             where a.etablissement = :#{#cadre.etablissement()}
               and a.genereeA >= :#{#cadre.debut()} and a.genereeA < :#{#cadre.fin()}
               and cast(a.niveau as String) = :niveau
               and (:#{#cadre.limitee()} = false or a.equipeId in :#{#cadre.equipes()})
             order by a.genereeA, cast(a.id as String)
            """)
    List<AlerteLue> alertes(@Param("cadre") Cadre cadre, @Param("niveau") String niveau, Limit plafond);

    /** Un instantané de l'établissement, sans période ni portée d'équipe : un appareil ne nomme personne. */
    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.DetailDesIndicateursRepository$AppareilLu(
                   p.numeroDeSerie, p.modele, p.entreEnParcA, p.usagerCourant, p.reattributions)
              from AppareilJpa p
             where p.etablissement = :etablissement
               and cast(p.famille as String) = :famille and cast(p.etat as String) = :etat
             order by p.numeroDeSerie
            """)
    List<AppareilLu> parc(@Param("etablissement") String etablissement, @Param("famille") String famille,
                          @Param("etat") String etat, Limit plafond);
}
