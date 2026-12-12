package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * La première ouverture d'une tâche par une personne (US-632, Liquibase 370) : une ligne par tâche et par personne.
 * La pastille « Tâches » compte les tâches ouvertes qui n'en ont pas pour la personne connectée.
 */
@Entity
@Table(name = "consultation_de_tache")
@IdClass(ConsultationDeTacheJpa.Cle.class)
public class ConsultationDeTacheJpa {

    @Id
    @Column(name = "tache", nullable = false)
    private UUID tache;

    @Id
    @Column(name = "personne", length = 128, nullable = false)
    private String personne;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "consultee_a", nullable = false)
    private Instant consulteeA;

    protected ConsultationDeTacheJpa() {
    }

    ConsultationDeTacheJpa(UUID tache, String personne, String etablissement, Instant consulteeA) {
        this.tache = tache;
        this.personne = personne;
        this.etablissement = etablissement;
        this.consulteeA = consulteeA;
    }

    /** Clé composite : une personne ouvre une tâche pour la première fois une seule fois. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private UUID tache;
        private String personne;

        public Cle() {
        }

        public Cle(UUID tache, String personne) {
            this.tache = tache;
            this.personne = personne;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(tache, cle.tache)
                    && Objects.equals(personne, cle.personne);
        }

        @Override
        public int hashCode() {
            return Objects.hash(tache, personne);
        }
    }
}
