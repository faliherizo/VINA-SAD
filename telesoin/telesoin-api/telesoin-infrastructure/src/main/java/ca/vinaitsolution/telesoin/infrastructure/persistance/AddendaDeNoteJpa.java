package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.intervention.AddendaDeNote;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Un addenda à une note d'intervention (critère 4.6, Liquibase 085), en ajout seul : la base refuse toute réécriture
 * hors destruction sur instruction.
 */
@Entity
@Immutable
@Table(name = "note_intervention_addenda")
public class AddendaDeNoteJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "note_id", nullable = false)
    private UUID noteId;

    @Column(name = "texte", length = 4000, nullable = false)
    private String texte;

    @Column(name = "auteur", length = 128, nullable = false)
    private String auteur;

    @Column(name = "consigne_a", nullable = false)
    private Instant consigneA;

    protected AddendaDeNoteJpa() {
    }

    static AddendaDeNoteJpa de(AddendaDeNote addenda) {
        AddendaDeNoteJpa ligne = new AddendaDeNoteJpa();
        ligne.identifiant = addenda.identifiant();
        ligne.etablissement = addenda.etablissement().code();
        ligne.usagerId = addenda.usager().valeur();
        ligne.noteId = addenda.note();
        ligne.texte = addenda.texte();
        ligne.auteur = addenda.auteur();
        ligne.consigneA = addenda.consigneA();
        return ligne;
    }

    AddendaDeNote versDomaine() {
        return new AddendaDeNote(identifiant, noteId, new IdentifiantUsager(usagerId),
                new IdentifiantEtablissement(etablissement), texte, auteur, consigneA);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
