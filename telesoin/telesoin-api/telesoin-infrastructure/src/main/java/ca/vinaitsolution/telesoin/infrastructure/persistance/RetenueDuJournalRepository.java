package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Ce que le gel d'usagers retient au journal d'utilisation : tout, depuis la première entrée scellée qui les désigne
 * (ADR-0115; ADR-0229). Une seule lecture, servie au relevé des faits de conservation ({@link FaitsDeConservationJpa})
 * et à l'épuration du journal ({@code EpurateurDuJournalJdbc}), qui la fait dans sa propre transaction.
 */
public interface RetenueDuJournalRepository extends Repository<EntreeJournalJpa, UUID> {

    /** Rang de la première entrée scellée qui désigne l'un de ces usagers; au-delà de tout rang s'il n'en est aucune. */
    default long premierRang(String etablissement, Collection<UUID> geles) {
        return premierRangParmi(etablissement, ClauseInJamaisVide.ouAucune(geles), Long.MAX_VALUE);
    }

    @Query("""
            select coalesce(min(j.rang), :aucun) from EntreeJournalJpa j
             where j.etablissement = :etablissement and j.rang is not null and j.usagerId in :geles
            """)
    long premierRangParmi(@Param("etablissement") String etablissement, @Param("geles") Collection<UUID> geles,
                          @Param("aucun") long aucun);
}
