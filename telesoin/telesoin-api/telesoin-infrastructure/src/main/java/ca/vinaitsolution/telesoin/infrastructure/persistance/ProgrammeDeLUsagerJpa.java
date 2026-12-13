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
 * Un programme auquel un usager est rattaché (critères 1.3 et 5.10, Liquibase 071). Les programmes d'un usager se
 * remplacent en bloc : une ligne ne se réécrit pas, elle s'efface ou s'insère.
 */
@Entity
@Immutable
@Table(name = "usager_programme")
@IdClass(ProgrammeDeLUsagerJpa.Cle.class)
public class ProgrammeDeLUsagerJpa extends EntiteAIdentifiantAttribue<ProgrammeDeLUsagerJpa.Cle> {

    @Id
    @Column(name = "usager_id")
    private UUID usagerId;

    @Id
    @Column(name = "programme_valeur_id")
    private UUID programme;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    protected ProgrammeDeLUsagerJpa() {
    }

    ProgrammeDeLUsagerJpa(UUID usagerId, String etablissement, UUID programme) {
        this.usagerId = usagerId;
        this.etablissement = etablissement;
        this.programme = programme;
    }

    UUID usagerId() {
        return usagerId;
    }

    UUID programme() {
        return programme;
    }

    @Override
    public Cle getId() {
        return new Cle(usagerId, programme);
    }

    /** Clé composite : l'usager et le programme. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private UUID usagerId;
        private UUID programme;

        public Cle() {
        }

        public Cle(UUID usagerId, UUID programme) {
            this.usagerId = usagerId;
            this.programme = programme;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(usagerId, cle.usagerId)
                    && Objects.equals(programme, cle.programme);
        }

        @Override
        public int hashCode() {
            return Objects.hash(usagerId, programme);
        }
    }
}
