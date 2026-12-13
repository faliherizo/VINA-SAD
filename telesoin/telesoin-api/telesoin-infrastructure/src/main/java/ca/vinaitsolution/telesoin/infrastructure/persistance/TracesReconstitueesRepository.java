package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.route.ReconstitutionDeTrace;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des tracés reconstitués, consommé par {@link DepotTracesReconstitueesJpa} seul. */
public interface TracesReconstitueesRepository extends JpaRepository<TraceReconstitueeJpa, TraceReconstitueeJpa.Cle> {

    /** Ce que la reprise consigne pour une route : son issue, son tracé s'il y en a un, l'instant. */
    record Consignation(String etablissement, ReconstitutionDeTrace.Issue issue, String trace, String passages) {
    }

    /**
     * Consigne l'issue de la route, sauf si une reprise concurrente l'a déjà consignée : la première fait foi
     * ({@code on conflict do nothing} sur PostgreSQL; refus de la clé compté zéro sur SQL Server).
     *
     * @return 1 si l'issue est consignée, 0 si elle l'était déjà
     */
    @Modifying
    @Query("""
            insert into TraceReconstitueeJpa (version, intervenant, etablissement, issue, trace, passages, reconstitueLe)
            values (:version, :intervenant, :#{#consignation.etablissement()}, :#{#consignation.issue()},
                    :#{#consignation.trace()}, :#{#consignation.passages()}, :le)
            on conflict do nothing
            """)
    int consigner(@Param("version") UUID version, @Param("intervenant") String intervenant,
                  @Param("consignation") Consignation consignation, @Param("le") Instant le);
}
