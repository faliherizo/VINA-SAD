package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Un code d'une dimension du ciblage d'un type de plan (critère 4.9, Liquibase 099), en ajout seul, sous le nom de
 * dimension de {@code Applicabilite#dimensions()}. La table porte l'établissement : la base la cloisonne.
 */
@Entity
@Immutable
@Table(name = "type_de_plan_ciblage_code")
@IdClass(CodeDeCiblageJpa.Cle.class)
public class CodeDeCiblageJpa extends EntiteAIdentifiantAttribue<CodeDeCiblageJpa.Cle> {

    @Id
    @Column(name = "ciblage_id")
    private UUID ciblageId;

    @Id
    @Column(name = "dimension", length = 16)
    private String dimension;

    @Id
    @Column(name = "code", length = 64)
    private String code;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    protected CodeDeCiblageJpa() {
    }

    CodeDeCiblageJpa(UUID ciblageId, String etablissement, String dimension, String code) {
        this.ciblageId = ciblageId;
        this.etablissement = etablissement;
        this.dimension = dimension;
        this.code = code;
    }

    UUID ciblageId() {
        return ciblageId;
    }

    String dimension() {
        return dimension;
    }

    String code() {
        return code;
    }

    @Override
    public Cle getId() {
        return new Cle(ciblageId, dimension, code);
    }

    /** Clé composite : un code figure au plus une fois par dimension d'un ciblage. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private UUID ciblageId;
        private String dimension;
        private String code;

        public Cle() {
        }

        public Cle(UUID ciblageId, String dimension, String code) {
            this.ciblageId = ciblageId;
            this.dimension = dimension;
            this.code = code;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(ciblageId, cle.ciblageId)
                    && Objects.equals(dimension, cle.dimension) && Objects.equals(code, cle.code);
        }

        @Override
        public int hashCode() {
            return Objects.hash(ciblageId, dimension, code);
        }
    }
}
