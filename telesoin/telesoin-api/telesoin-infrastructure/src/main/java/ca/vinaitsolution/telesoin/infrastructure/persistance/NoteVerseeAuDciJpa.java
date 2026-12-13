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
 * Le marquage d'une note d'intervention versée au DCI, avec le message qui l'a portée (critère 19.10, ADR-0066,
 * Liquibase 110), en ajout seul : une note se verse une fois, la base refuse la seconde.
 */
@Entity
@Immutable
@Table(name = "note_versee_au_dci")
@IdClass(NoteVerseeAuDciJpa.Cle.class)
public class NoteVerseeAuDciJpa extends EntiteAIdentifiantAttribue<NoteVerseeAuDciJpa.Cle> {

    @Id
    @Column(name = "etablissement", length = 32)
    private String etablissement;

    @Id
    @Column(name = "note_id")
    private UUID note;

    @Column(name = "message_id", nullable = false)
    private UUID message;

    protected NoteVerseeAuDciJpa() {
    }

    NoteVerseeAuDciJpa(String etablissement, UUID note, UUID message) {
        this.etablissement = etablissement;
        this.note = note;
        this.message = message;
    }

    @Override
    public Cle getId() {
        return new Cle(etablissement, note);
    }

    /** Clé composite : l'établissement et la note versée. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private String etablissement;
        private UUID note;

        public Cle() {
        }

        public Cle(String etablissement, UUID note) {
            this.etablissement = etablissement;
            this.note = note;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(etablissement, cle.etablissement)
                    && Objects.equals(note, cle.note);
        }

        @Override
        public int hashCode() {
            return Objects.hash(etablissement, note);
        }
    }
}
