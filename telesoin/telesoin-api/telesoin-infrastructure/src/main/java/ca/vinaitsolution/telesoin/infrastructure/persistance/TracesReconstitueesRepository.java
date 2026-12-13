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
     * Consigne l'issue de la route, sauf si une reprise concurrente l'a déjà consignée : la première fait foi. Une issue
     * consignée est lue par sa clé, pas réinsérée, pour que SQL Server ne refuse aucune clé (chaque refus y écrit une
     * ligne {@code ERROR} au journal); seules deux reprises simultanées passent la lecture ensemble, et
     * {@link #inserer} les départage.
     *
     * @return 1 si l'issue est consignée, 0 si elle l'était déjà
     */
    default int consigner(UUID version, String intervenant, Consignation consignation, Instant le) {
        return existsById(new TraceReconstitueeJpa.Cle(version, intervenant)) ? 0
                : inserer(version, intervenant, consignation, le);
    }

    /**
     * Insère l'issue, sauf si une reprise simultanée vient de la consigner ({@code on conflict do nothing} sur
     * PostgreSQL; refus de la clé compté zéro sur SQL Server, avec sa ligne {@code ERROR} au journal).
     *
     * @return 1 si l'issue est insérée, 0 si elle l'était déjà
     */
    @Modifying
    @Query("""
            insert into TraceReconstitueeJpa (version, intervenant, etablissement, issue, trace, passages, reconstitueLe)
            values (:version, :intervenant, :#{#consignation.etablissement()}, :#{#consignation.issue()},
                    :#{#consignation.trace()}, :#{#consignation.passages()}, :le)
            on conflict do nothing
            """)
    int inserer(@Param("version") UUID version, @Param("intervenant") String intervenant,
                @Param("consignation") Consignation consignation, @Param("le") Instant le);
}
