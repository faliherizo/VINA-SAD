package ca.vinaitsolution.telesoin.domain.continuite;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.util.Optional;

/**
 * La reprise des services suspendus d'un usager (critère 5.11, ADR-0044) : le jour, au calendrier de
 * l'établissement, à compter duquel ils reprennent, une note facultative — retour à domicile, fin
 * d'hospitalisation — et qui l'a décidée.
 */
public record Reprise(LocalDate le, Optional<String> note, Geste geste) {

    static final int NOTE_MAXIMALE = 512;

    public Reprise {
        if (le == null || geste == null) {
            throw new RegleMetierViolee("refus.domaine.continuite.reprise-dit-compter-quel-jour-services-reprennent",
                    "Une reprise dit à compter de quel jour les services reprennent.");
        }
        note = note == null ? Optional.empty() : note.map(String::strip).filter(texte -> !texte.isEmpty());
        if (note.map(String::length).orElse(0) > NOTE_MAXIMALE) {
            throw new RegleMetierViolee("refus.domaine.continuite.note-reprise-tient-caracteres",
                    "La note de reprise tient en {{noteMaximale}} caractères.",
                    ParametreDeRefus.texte("noteMaximale", String.valueOf(NOTE_MAXIMALE)));
        }
    }
}
