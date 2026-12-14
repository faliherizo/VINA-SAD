package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.time.Instant;
import java.util.Collection;
import java.util.UUID;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Ce que l'épuration du journal d'utilisation lit et retire (Devis 16.14, 16.19; ADR-0036, ADR-0267), en JPQL,
 * consommé par l'épurateur du journal seul, dans sa transaction : la base n'ouvre le journal qu'à l'ancre posée dans
 * celle-ci, et seulement aux entrées antérieures au seuil, de rang au plus celui de l'ancre (Liquibase 082, 305).
 *
 * <p>Une entrée visée est antérieure au seuil, de rang au plus celui de l'ancre (ou antérieure au scellement), et ne
 * désigne aucun usager gelé.
 */
public interface EpurationDuJournalRepository extends Repository<EntreeJournalJpa, UUID> {

    /** Premier rang scellé au seuil ou après; zéro s'il n'en est aucun. */
    @Query("""
            select coalesce(min(j.rang), 0) from EntreeJournalJpa j
             where j.etablissement = :etablissement and j.rang is not null and j.survenuA >= :seuil
            """)
    long premierRangRecent(@Param("etablissement") String etablissement, @Param("seuil") Instant seuil);

    /** Dernier rang scellé; zéro s'il n'en est aucun. */
    @Query("""
            select coalesce(max(j.rang), 0) from EntreeJournalJpa j
             where j.etablissement = :etablissement and j.rang is not null
            """)
    long dernierRangScelle(@Param("etablissement") String etablissement);

    @Query("select j.empreinte from EntreeJournalJpa j where j.etablissement = :etablissement and j.rang = :rang")
    String empreinteAuRang(@Param("etablissement") String etablissement, @Param("rang") long rang);

    default long compterLesVisees(String etablissement, Instant seuil, long rang, Collection<UUID> geles) {
        return compterParmi(etablissement, seuil, rang, ClauseInJamaisVide.ouAucune(geles));
    }

    default int deleteLesVisees(String etablissement, Instant seuil, long rang, Collection<UUID> geles) {
        return deleteParmi(etablissement, seuil, rang, ClauseInJamaisVide.ouAucune(geles));
    }

    @Query("""
            select count(j) from EntreeJournalJpa j
             where j.etablissement = :etablissement and j.survenuA < :seuil and (j.rang is null or j.rang <= :rang)
               and (j.usagerId is null or j.usagerId not in :geles)
            """)
    long compterParmi(@Param("etablissement") String etablissement, @Param("seuil") Instant seuil,
                      @Param("rang") long rang, @Param("geles") Collection<UUID> geles);

    @Modifying
    @Query("""
            delete from EntreeJournalJpa j
             where j.etablissement = :etablissement and j.survenuA < :seuil and (j.rang is null or j.rang <= :rang)
               and (j.usagerId is null or j.usagerId not in :geles)
            """)
    int deleteParmi(@Param("etablissement") String etablissement, @Param("seuil") Instant seuil,
                    @Param("rang") long rang, @Param("geles") Collection<UUID> geles);
}
