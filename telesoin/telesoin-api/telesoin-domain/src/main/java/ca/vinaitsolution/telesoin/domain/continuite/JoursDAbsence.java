package ca.vinaitsolution.telesoin.domain.continuite;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Des jours civils consécutifs, premier et dernier compris, au calendrier de l'établissement (US-584) : la durée
 * d'une absence, la part qu'un transfert temporaire couvre, ou celle qui reste à réaffecter occurrence par
 * occurrence.
 */
public record JoursDAbsence(LocalDate du, LocalDate au) {

    public JoursDAbsence {
        if (du == null || au == null || au.isBefore(du)) {
            throw new RegleMetierViolee("refus.domaine.continuite.jours-absence-premier-dernier",
                    "Des jours d'absence ont un premier et un dernier jour, le dernier au plus tôt le premier.");
        }
    }

    /** Le nombre de jours, premier et dernier compris. */
    public long nombre() {
        return ChronoUnit.DAYS.between(du, au) + 1;
    }
}
