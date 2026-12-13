package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.route.ReconstitutionDeTrace;
import ca.vinaitsolution.telesoin.domain.route.TraceDeRoute;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * L'issue de la reprise d'une route restée sans tracé (critère 6.3; ADR-0144, Liquibase 196), en ajout seul : une par
 * route, la première fait foi. Elle ne s'écrit que par {@link TracesReconstitueesRepository#consigner}.
 */
@Entity
@Immutable
@Table(name = "trace_reconstituee")
@IdClass(TraceReconstitueeJpa.Cle.class)
public class TraceReconstitueeJpa {

    @Id
    @Column(name = "version_id")
    private UUID version;

    @Id
    @Column(name = "intervenant", length = 128)
    private String intervenant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Enumerated(EnumType.STRING)
    @Column(name = "issue", length = 16, nullable = false)
    private ReconstitutionDeTrace.Issue issue;

    @Column(name = "trace")
    private String trace;

    @Column(name = "passages")
    private String passages;

    @Column(name = "reconstitue_le", nullable = false)
    private Instant reconstitueLe;

    protected TraceReconstitueeJpa() {
    }

    /** Le tracé reconstitué, s'il l'a été, avec l'instant de sa reconstitution. */
    Optional<TraceDeRoute> trace() {
        if (issue != ReconstitutionDeTrace.Issue.RECONSTITUE) {
            return Optional.empty();
        }
        return Optional.of(TraceDeRoute.relu(trace, passages).reconstitueLe(reconstitueLe));
    }

    /** Clé composite : la version et l'intervenant de la route reprise. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private UUID version;
        private String intervenant;

        public Cle() {
        }

        public Cle(UUID version, String intervenant) {
            this.version = version;
            this.intervenant = intervenant;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(version, cle.version)
                    && Objects.equals(intervenant, cle.intervenant);
        }

        @Override
        public int hashCode() {
            return Objects.hash(version, intervenant);
        }
    }
}
