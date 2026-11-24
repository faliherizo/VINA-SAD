package ca.vinaitsolution.telesoin.application.signature;

import ca.vinaitsolution.telesoin.domain.intervention.AddendaDeNote;
import ca.vinaitsolution.telesoin.domain.intervention.DepotInterventions;
import ca.vinaitsolution.telesoin.domain.intervention.NoteIntervention;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.signature.DocumentSignable;
import ca.vinaitsolution.telesoin.domain.signature.FormeCanonique;
import ca.vinaitsolution.telesoin.domain.signature.TypeDeDocument;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Les notes d'intervention et leurs addenda, comme documents signables (critères 4.6 et 4.8, ADR-0039, ADR-0041) :
 * deux types, parce qu'un addenda s'ajoute après la note sans la changer — la signature de la note reste liée à son
 * empreinte, et l'addenda se signe à son tour. L'identifiant d'un addenda est celui de sa note suivi de {@code -a-} et
 * du sien.
 */
public final class NotesDInterventionSignables {

    public static final TypeDeDocument NOTE = new TypeDeDocument("note-d-intervention");
    public static final TypeDeDocument ADDENDA = new TypeDeDocument("addenda-de-note");

    private static final String UUID_TEXTE = "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";
    private static final Pattern IDENTIFIANT_D_ADDENDA = Pattern.compile("(" + UUID_TEXTE + ")-a-(" + UUID_TEXTE + ")");
    private static final Pattern IDENTIFIANT_DE_NOTE = Pattern.compile(UUID_TEXTE);

    private NotesDInterventionSignables() {
    }

    /** L'identifiant de document d'un addenda. */
    public static String identifiant(UUID note, UUID addenda) {
        return note + "-a-" + addenda;
    }

    /** La source des notes d'intervention. */
    public static SourceDeDocuments notes(DepotInterventions depot) {
        return new SourceDeDocuments() {
            @Override
            public TypeDeDocument type() {
                return NOTE;
            }

            @Override
            public String libelle() {
                return "Note d'intervention";
            }

            @Override
            public Optional<DocumentSignable> document(ContexteAutorisation contexte, IdentifiantUsager usager,
                                                       String identifiant) {
                if (!IDENTIFIANT_DE_NOTE.matcher(identifiant).matches()) {
                    return Optional.empty();
                }
                return note(depot, contexte, usager, UUID.fromString(identifiant)).map(note -> documentDeNote(note,
                        identifiant));
            }
        };
    }

    /** La source des addenda de notes. */
    public static SourceDeDocuments addenda(DepotInterventions depot) {
        return new SourceDeDocuments() {
            @Override
            public TypeDeDocument type() {
                return ADDENDA;
            }

            @Override
            public String libelle() {
                return "Addenda d'une note d'intervention";
            }

            @Override
            public Optional<DocumentSignable> document(ContexteAutorisation contexte, IdentifiantUsager usager,
                                                       String identifiant) {
                Matcher lu = IDENTIFIANT_D_ADDENDA.matcher(identifiant);
                if (!lu.matches()) {
                    return Optional.empty();
                }
                UUID note = UUID.fromString(lu.group(1));
                UUID addenda = UUID.fromString(lu.group(2));
                return note(depot, contexte, usager, note).flatMap(laNote -> depot.addendaDe(contexte, List.of(note))
                        .stream().filter(un -> un.identifiant().equals(addenda)).findFirst()
                        .map(un -> documentDAddenda(laNote, un, identifiant)));
            }
        };
    }

    /** La note, si elle est de cet usager dans l'établissement du contexte. */
    private static Optional<NoteIntervention> note(DepotInterventions depot, ContexteAutorisation contexte,
                                                   IdentifiantUsager usager, UUID identifiant) {
        return depot.note(contexte, identifiant).filter(note -> note.usager().equals(usager))
                .filter(note -> note.etablissement().equals(contexte.etablissement()));
    }

    private static DocumentSignable documentDeNote(NoteIntervention note, String identifiant) {
        FormeCanonique forme = FormeCanonique.de(NOTE)
                .ligne("note", note.identifiant())
                .ligne("usager", note.usager().valeur())
                .ligne("type", note.type().valeur())
                .ligne("resume", note.resume())
                .ligne("realiseeA", note.realiseeA())
                .ligne("consigneeA", note.consigneeA())
                .ligne("auteur", note.auteur());
        return new DocumentSignable(new DocumentSignable.Reference(NOTE, identifiant), note.etablissement(),
                note.usager(), note.auteur(), "Note d'intervention", forme.texte());
    }

    private static DocumentSignable documentDAddenda(NoteIntervention note, AddendaDeNote addenda,
                                                     String identifiant) {
        FormeCanonique forme = FormeCanonique.de(ADDENDA)
                .ligne("addenda", addenda.identifiant())
                .ligne("note", note.identifiant())
                .ligne("usager", addenda.usager().valeur())
                .ligne("texte", addenda.texte())
                .ligne("consigneA", addenda.consigneA())
                .ligne("auteur", addenda.auteur());
        return new DocumentSignable(new DocumentSignable.Reference(ADDENDA, identifiant), addenda.etablissement(),
                addenda.usager(), addenda.auteur(), "Addenda d'une note d'intervention", forme.texte());
    }
}
