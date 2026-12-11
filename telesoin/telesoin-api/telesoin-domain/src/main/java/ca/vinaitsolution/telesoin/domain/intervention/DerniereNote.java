package ca.vinaitsolution.telesoin.domain.intervention;

import java.util.Collection;
import java.util.Comparator;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * La dernière note d'intervention d'un usager telle qu'un formulaire la reprend (critère 4.4, US-614, ADR-0217).
 *
 * <p>« Dernière » au sens de l'intervention, non de la saisie : une note consignée en retard pour une visite d'hier ne
 * passe pas devant celle de ce matin. Une note corrigée ne se reprend pas — sa rectification dit ce qui est tenu pour
 * vrai, et elle reprend l'instant de l'intervention qu'elle corrige (AD-24) : à instant égal, la plus récemment
 * consignée l'emporte.
 */
public final class DerniereNote {

    private static final Comparator<NoteIntervention> CHRONOLOGIE = Comparator
            .comparing(NoteIntervention::realiseeA).thenComparing(NoteIntervention::consigneeA);

    private DerniereNote() {
    }

    /** La plus récente de ces notes qui n'a pas été rectifiée par une autre d'entre elles. */
    public static Optional<NoteIntervention> parmi(Collection<NoteIntervention> notes) {
        Set<UUID> rectifiees = notes.stream().map(NoteIntervention::noteRectifiee).filter(Objects::nonNull)
                .collect(Collectors.toSet());
        return notes.stream().filter(note -> !rectifiees.contains(note.identifiant())).max(CHRONOLOGIE);
    }
}
