package ca.vinaitsolution.telesoin.domain.horaire;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalTime;

/**
 * Une pause dans un quart, en heures locales de l'établissement (critère 5.1 du Devis). Elle ne compte
 * pas dans la disponibilité : on ne planifie pas une visite pendant le repas de l'intervenante. Dans un
 * quart de nuit, une pause peut elle-même passer minuit.
 */
public record Pause(LocalTime debut, LocalTime fin) {

    public Pause {
        if (debut == null || fin == null) {
            throw new RegleMetierViolee("Une pause a une heure de début et une heure de fin.");
        }
        if (debut.equals(fin)) {
            throw new RegleMetierViolee("Une pause finit à une autre heure que celle où elle commence.");
        }
    }
}
