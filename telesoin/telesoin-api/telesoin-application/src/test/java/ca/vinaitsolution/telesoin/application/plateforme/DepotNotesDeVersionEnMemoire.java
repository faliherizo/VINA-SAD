package ca.vinaitsolution.telesoin.application.plateforme;

import ca.vinaitsolution.telesoin.domain.plateforme.DepotNotesDeVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.NoteDeVersion;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Double en mémoire du dépôt des notes de version (ADR-0038). */
public class DepotNotesDeVersionEnMemoire implements DepotNotesDeVersion {

    private final Map<UUID, NoteDeVersion> notes = new LinkedHashMap<>();

    public DepotNotesDeVersionEnMemoire() {
        this(List.of());
    }

    public DepotNotesDeVersionEnMemoire(List<NoteDeVersion> depart) {
        depart.forEach(this::enregistrer);
    }

    @Override
    public List<NoteDeVersion> toutes() {
        List<NoteDeVersion> toutes = new ArrayList<>(notes.values());
        toutes.sort(Comparator.comparing((NoteDeVersion note) -> note.contenu().dateDEffet()).reversed());
        return toutes;
    }

    @Override
    public Optional<NoteDeVersion> parIdentifiant(UUID identifiant) {
        return Optional.ofNullable(notes.get(identifiant));
    }

    @Override
    public void enregistrer(NoteDeVersion note) {
        notes.put(note.identifiant(), note);
    }
}
