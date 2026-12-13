package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.plateforme.ElementDeNote;
import ca.vinaitsolution.telesoin.domain.plateforme.PublicDeLaNote;
import ca.vinaitsolution.telesoin.domain.plateforme.RubriqueDeNote;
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

/**
 * Un élément d'une note de version, à son rang (Devis 15.3, Liquibase 084). Les éléments d'un brouillon se remplacent
 * d'un bloc; ceux d'une note publiée sont figés — sur PostgreSQL, la base refuse d'y toucher.
 */
@Entity
@Immutable
@Table(name = "note_de_version_element")
@IdClass(ElementDeNoteDeVersionJpa.Cle.class)
public class ElementDeNoteDeVersionJpa extends EntiteAIdentifiantAttribue<ElementDeNoteDeVersionJpa.Cle> {

    @Id
    @Column(name = "note")
    private UUID note;

    @Id
    @Column(name = "rang")
    private int rang;

    @Enumerated(EnumType.STRING)
    @Column(name = "rubrique", length = 24, nullable = false)
    private RubriqueDeNote rubrique;

    @Enumerated(EnumType.STRING)
    @Column(name = "public_vise", length = 16, nullable = false)
    private PublicDeLaNote publicVise;

    @Column(name = "texte", length = 1000, nullable = false)
    private String texte;

    @Column(name = "texte_en", length = 1000)
    private String texteEn;

    protected ElementDeNoteDeVersionJpa() {
    }

    /** L'élément à ce rang (à partir de 1) de la note. */
    static ElementDeNoteDeVersionJpa de(UUID note, int rang, ElementDeNote element) {
        ElementDeNoteDeVersionJpa ligne = new ElementDeNoteDeVersionJpa();
        ligne.note = note;
        ligne.rang = rang;
        ligne.rubrique = element.rubrique();
        ligne.publicVise = element.publicVise();
        ligne.texte = element.texte();
        ligne.texteEn = element.texteAnglais();
        return ligne;
    }

    UUID note() {
        return note;
    }

    ElementDeNote versDomaine() {
        return new ElementDeNote(rubrique, publicVise, texte, texteEn);
    }

    @Override
    public Cle getId() {
        return new Cle(note, rang);
    }

    /** Clé composite : la note et le rang de l'élément. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private UUID note;
        private int rang;

        public Cle() {
        }

        Cle(UUID note, int rang) {
            this.note = note;
            this.rang = rang;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(note, cle.note) && rang == cle.rang;
        }

        @Override
        public int hashCode() {
            return Objects.hash(note, rang);
        }
    }
}
