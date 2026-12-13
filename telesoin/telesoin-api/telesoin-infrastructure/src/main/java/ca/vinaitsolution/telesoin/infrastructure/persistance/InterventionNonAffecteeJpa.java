package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.route.PlanDeRoutes;
import ca.vinaitsolution.telesoin.domain.route.RaisonDeNonAffectation;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Une intervention qu'aucune route d'une version n'a pu accueillir, et pourquoi (critère 6.7; Liquibase 106). */
@Entity
@Immutable
@Table(name = "intervention_non_affectee")
@IdClass(InterventionNonAffecteeJpa.Cle.class)
public class InterventionNonAffecteeJpa extends EntiteAIdentifiantAttribue<InterventionNonAffecteeJpa.Cle> {

    @Id
    @Column(name = "version_id")
    private UUID version;

    @Id
    @Column(name = "occurrence_id")
    private UUID occurrence;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Enumerated(EnumType.STRING)
    @Column(name = "raison", length = 32, nullable = false)
    private RaisonDeNonAffectation raison;

    protected InterventionNonAffecteeJpa() {
    }

    static InterventionNonAffecteeJpa de(UUID version, String etablissement, PlanDeRoutes.NonAffectee laissee) {
        InterventionNonAffecteeJpa ligne = new InterventionNonAffecteeJpa();
        ligne.version = version;
        ligne.occurrence = laissee.occurrence();
        ligne.etablissement = etablissement;
        ligne.raison = laissee.raison();
        return ligne;
    }

    PlanDeRoutes.NonAffectee versDomaine() {
        return new PlanDeRoutes.NonAffectee(occurrence, raison);
    }

    @Override
    public Cle getId() {
        return new Cle(version, occurrence);
    }

    /** Clé composite : la version et l'intervention laissée hors des routes. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private UUID version;
        private UUID occurrence;

        public Cle() {
        }

        public Cle(UUID version, UUID occurrence) {
            this.version = version;
            this.occurrence = occurrence;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(version, cle.version)
                    && Objects.equals(occurrence, cle.occurrence);
        }

        @Override
        public int hashCode() {
            return Objects.hash(version, occurrence);
        }
    }
}
