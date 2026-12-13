package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotNotesDeVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.ElementDeNote;
import ca.vinaitsolution.telesoin.domain.plateforme.NoteDeVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.NoteDeVersionInvalide;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Notes de version de la plateforme (Devis 15.3, Liquibase 084; ADR-0038, ADR-0229).
 *
 * <p>Un brouillon se remplace en bloc : sa ligne est mise à jour et ses éléments réécrits. Une note publiée est figée —
 * sur PostgreSQL, la base elle-même refuse de la modifier ou de toucher à ses éléments; la publication est donc la
 * dernière écriture d'une note.
 */
@Repository
public class DepotNotesDeVersionJpa implements DepotNotesDeVersion {

    private final NotesDeVersionRepository notes;
    private final ElementsDeNotesDeVersionRepository elements;

    public DepotNotesDeVersionJpa(NotesDeVersionRepository notes, ElementsDeNotesDeVersionRepository elements) {
        this.notes = notes;
        this.elements = elements;
    }

    @Override
    @Transactional(readOnly = true)
    public List<NoteDeVersion> toutes() {
        Map<UUID, List<ElementDeNote>> parNote = elements.findAllByOrderByNoteAscRangAsc().stream()
                .collect(Collectors.groupingBy(ElementDeNoteDeVersionJpa::note,
                        Collectors.mapping(ElementDeNoteDeVersionJpa::versDomaine, Collectors.toList())));
        return notes.findAllByOrderByDateDEffetDescNumeroDeVersionDesc().stream()
                .map(note -> note.versDomaine(parNote.getOrDefault(note.getId(), List.of()))).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<NoteDeVersion> parIdentifiant(UUID identifiant) {
        return notes.findById(identifiant).map(note -> note.versDomaine(elements.findByNoteOrderByRangAsc(identifiant)
                .stream().map(ElementDeNoteDeVersionJpa::versDomaine).toList()));
    }

    /**
     * Une note qui annonce le numéro d'une autre est refusée par l'unicité du numéro, à l'écriture même, et traduite en
     * refus métier; tout autre refus de la base reste une erreur.
     */
    @Override
    @Transactional
    public void enregistrer(NoteDeVersion note) {
        NoteDeVersionJpa ligne = notes.findById(note.identifiant())
                .orElseGet(() -> NoteDeVersionJpa.nouvelle(note)).decrire(note);
        try {
            notes.saveAndFlush(ligne);
        } catch (DataIntegrityViolationException refus) {
            if (!ViolationDUnicite.est(refus)) {
                throw refus;
            }
            throw new NoteDeVersionInvalide("refus.infrastructure.plateforme.note-annonce-version",
                    "Une note annonce déjà la version {{numeroDeVersion}}.",
                    ParametreDeRefus.texte("numeroDeVersion", note.contenu().numeroDeVersion()));
        }
        if (note.publication().isEmpty()) {
            reecrireLesElements(note.identifiant(), note.contenu().elements());
        }
    }

    private void reecrireLesElements(UUID note, List<ElementDeNote> nouveaux) {
        elements.deleteAll(elements.findByNoteOrderByRangAsc(note));
        elements.flush();
        elements.saveAllAndFlush(IntStream.range(0, nouveaux.size())
                .mapToObj(rang -> ElementDeNoteDeVersionJpa.de(note, rang + 1, nouveaux.get(rang))).toList());
    }
}
