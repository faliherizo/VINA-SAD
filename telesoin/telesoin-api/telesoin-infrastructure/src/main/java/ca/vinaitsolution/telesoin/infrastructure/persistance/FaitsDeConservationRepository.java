package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Lectures des faits dont courent les durées de conservation (ADR-0036; ADR-0229), consommées par
 * {@link FaitsDeConservationJpa} seul : des dates et des identifiants techniques, rien d'autre du dossier.
 */
public interface FaitsDeConservationRepository extends Repository<UsagerJpa, UUID> {

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.FaitsLusDeLUsager(u.identifiant, u.creeA,
                   u.modifieA,
                   (select max(j.survenuA) from EntreeJournalJpa j where j.etablissement = u.etablissement
                       and j.usagerId = u.identifiant and j.acte not in :gestesDeLaConservation),
                   (select max(e.clotureA) from EpisodeSuiviJpa e where e.etablissement = u.etablissement
                       and e.usagerId = u.identifiant),
                   (select count(e) from EpisodeSuiviJpa e where e.etablissement = u.etablissement
                       and e.usagerId = u.identifiant and e.clotureA is null))
              from UsagerJpa u where u.etablissement = :etablissement order by u.identifiant
            """)
    List<FaitsLusDeLUsager> usagers(@Param("etablissement") String etablissement,
                                    @Param("gestesDeLaConservation") Collection<ActeJournalise> gestesDeLaConservation);

    boolean existsByEtablissementAndIdentifiant(String etablissement, UUID identifiant);

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.PieceConservee(p.identifiant, p.usagerId,
                   p.categorie, v.code, p.deposeeLe)
              from PieceJointeJpa p join ValeurReferentielJpa v on v.id = p.categorie
             where p.etablissement = :etablissement order by p.usagerId, p.deposeeLe, p.identifiant
            """)
    List<PieceConservee> piecesJointes(@Param("etablissement") String etablissement);

    @Query("""
            select count(j) from EntreeJournalJpa j
             where j.etablissement = :etablissement and j.survenuA < :avant
               and (j.rang is null or j.rang < :premierGele)
               and (j.usagerId is null or j.usagerId not in :geles)
            """)
    long entreesDuJournalAvant(@Param("etablissement") String etablissement, @Param("avant") Instant avant,
                               @Param("premierGele") long premierGele, @Param("geles") Collection<UUID> geles);
}
