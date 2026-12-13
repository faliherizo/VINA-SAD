package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.interfacage.NoteATransmettre;
import ca.vinaitsolution.telesoin.domain.interfacage.SourcesDCI;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Les notes d'intervention à verser au DCI, avec l'identité de l'usager (critère 19.10, ADR-0066, Liquibase 110;
 * ADR-0229); le type de la note est le code externe de sa valeur de référentiel, à défaut son code. Une note réservée
 * une seconde fois est refusée par la base.
 */
@Repository
public class SourcesDCIJpa implements SourcesDCI {

    private final NotesVerseesAuDciRepository notes;

    public SourcesDCIJpa(NotesVerseesAuDciRepository notes) {
        this.notes = notes;
    }

    @Override
    @Transactional(readOnly = true)
    public List<NoteATransmettre> enAttente(IdentifiantEtablissement etablissement, int limite) {
        return notes.enAttente(etablissement.code(), Limit.of(limite)).stream().map(note -> new NoteATransmettre(
                note.note(), Optional.ofNullable(note.rectifiee()), note.type(), note.resume(), note.dureeMinutes(),
                note.auteur(), note.realiseeA(), new NumeroAssuranceMaladie(note.nam()), note.nom(), note.prenom(),
                note.naissance())).toList();
    }

    @Override
    @Transactional
    public void reserver(IdentifiantEtablissement etablissement, UUID note, UUID message) {
        notes.saveAndFlush(new NoteVerseeAuDciJpa(etablissement.code(), note, message));
    }
}
