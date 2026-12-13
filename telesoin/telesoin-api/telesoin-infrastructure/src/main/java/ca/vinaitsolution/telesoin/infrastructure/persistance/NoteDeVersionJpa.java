package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.plateforme.ContenuDeLaNote;
import ca.vinaitsolution.telesoin.domain.plateforme.ElementDeNote;
import ca.vinaitsolution.telesoin.domain.plateforme.NoteDeVersion;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Une note de version de la plateforme (Devis 15.3, Liquibase 084; ADR-0038). Un brouillon se réécrit; une note
 * publiée est figée — sur PostgreSQL, la base elle-même refuse de la modifier. Sa rédaction (auteur et instant) ne
 * change jamais : elle n'est écrite qu'à l'inscription.
 */
@Entity
@Table(name = "note_de_version")
public class NoteDeVersionJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "numero_de_version", length = 40, nullable = false)
    private String numeroDeVersion;

    @Column(name = "titre", length = 200, nullable = false)
    private String titre;

    @Column(name = "titre_en", length = 200)
    private String titreEn;

    @Column(name = "publication_prevue_le", nullable = false)
    private LocalDate publicationPrevueLe;

    @Column(name = "date_d_effet", nullable = false)
    private LocalDate dateDEffet;

    @Column(name = "etat", length = 16, nullable = false)
    private String etat;

    @Column(name = "redigee_par", length = 128, nullable = false, updatable = false)
    private String redigeePar;

    @Column(name = "redigee_a", nullable = false, updatable = false)
    private Instant redigeeA;

    @Column(name = "publiee_par", length = 128)
    private String publieePar;

    @Column(name = "publiee_a")
    private Instant publieeA;

    protected NoteDeVersionJpa() {
    }

    /** Une note qui n'est pas encore en base : son identifiant et sa rédaction. */
    static NoteDeVersionJpa nouvelle(NoteDeVersion note) {
        NoteDeVersionJpa ligne = new NoteDeVersionJpa();
        ligne.identifiant = note.identifiant();
        ligne.redigeePar = note.redaction().par();
        ligne.redigeeA = note.redaction().a();
        return ligne;
    }

    /** Reprend le contenu, l'état et la publication de la note; la rédaction reste celle de l'inscription. */
    NoteDeVersionJpa decrire(NoteDeVersion note) {
        ContenuDeLaNote contenu = note.contenu();
        numeroDeVersion = contenu.numeroDeVersion();
        titre = contenu.titre();
        titreEn = contenu.titreAnglais();
        publicationPrevueLe = contenu.publicationPrevueLe();
        dateDEffet = contenu.dateDEffet();
        etat = note.etat().name();
        publieePar = note.publication().map(NoteDeVersion.Signature::par).orElse(null);
        publieeA = note.publication().map(NoteDeVersion.Signature::a).orElse(null);
        return this;
    }

    NoteDeVersion versDomaine(List<ElementDeNote> elements) {
        return new NoteDeVersion(identifiant,
                new ContenuDeLaNote(numeroDeVersion, titre, publicationPrevueLe, dateDEffet, elements, titreEn),
                new NoteDeVersion.Signature(redigeePar, redigeeA),
                publieePar == null ? null : new NoteDeVersion.Signature(publieePar, publieeA));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
