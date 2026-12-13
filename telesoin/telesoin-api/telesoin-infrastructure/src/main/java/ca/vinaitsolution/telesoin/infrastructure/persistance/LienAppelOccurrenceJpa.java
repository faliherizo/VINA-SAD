package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.servicerendu.LienDAppel;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Le lien entre une occurrence planifiée et l'appel qui l'a réalisée (critère 5.8; ADR-0074, Liquibase 116), en ajout
 * seul. Il ne s'écrit que par {@link LiensDAppelRepository#lier}, qui laisse le premier lien faire foi.
 */
@Entity
@Immutable
@Table(name = "lien_appel_occurrence")
@IdClass(LienAppelOccurrenceJpa.Cle.class)
public class LienAppelOccurrenceJpa {

    @Id
    @Column(name = "occurrence_id")
    private UUID occurrence;

    @Id
    @Column(name = "appel_id")
    private UUID appel;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "relie_par", length = 128, nullable = false)
    private String reliePar;

    @Column(name = "relie_le", nullable = false)
    private Instant relieLe;

    protected LienAppelOccurrenceJpa() {
    }

    LienDAppel versDomaine() {
        return new LienDAppel(occurrence, appel, new IdentifiantEtablissement(etablissement), reliePar, relieLe);
    }

    /** Clé composite : l'occurrence et l'appel qu'elle relie. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private UUID occurrence;
        private UUID appel;

        public Cle() {
        }

        public Cle(UUID occurrence, UUID appel) {
            this.occurrence = occurrence;
            this.appel = appel;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(occurrence, cle.occurrence)
                    && Objects.equals(appel, cle.appel);
        }

        @Override
        public int hashCode() {
            return Objects.hash(occurrence, appel);
        }
    }
}
