package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.servicerendu.LienDeConsultation;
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
 * Le lien entre une occurrence planifiée et la consultation consignée qui l'a réalisée (critère 5.8; ADR-0076,
 * Liquibase 118), en ajout seul. Il ne s'écrit que par {@link LiensDeConsultationRepository#lier}, qui laisse le premier
 * lien faire foi.
 */
@Entity
@Immutable
@Table(name = "lien_consultation_occurrence")
@IdClass(LienDeConsultationJpa.Cle.class)
public class LienDeConsultationJpa {

    @Id
    @Column(name = "occurrence_id")
    private UUID occurrence;

    @Id
    @Column(name = "consultation_id")
    private UUID consultation;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "relie_par", length = 128, nullable = false)
    private String reliePar;

    @Column(name = "relie_le", nullable = false)
    private Instant relieLe;

    protected LienDeConsultationJpa() {
    }

    LienDeConsultation versDomaine() {
        return new LienDeConsultation(occurrence, consultation, new IdentifiantEtablissement(etablissement), reliePar,
                relieLe);
    }

    /** Clé composite : l'occurrence et la consultation qu'elle relie. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private UUID occurrence;
        private UUID consultation;

        public Cle() {
        }

        public Cle(UUID occurrence, UUID consultation) {
            this.occurrence = occurrence;
            this.consultation = consultation;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(occurrence, cle.occurrence)
                    && Objects.equals(consultation, cle.consultation);
        }

        @Override
        public int hashCode() {
            return Objects.hash(occurrence, consultation);
        }
    }
}
