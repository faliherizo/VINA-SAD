package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;

/**
 * Combien de temps le compte de l'usager reste ouvert après la clôture de son dernier épisode de suivi (US-645, DYN-05,
 * ADR-0244) : de 1 à 365 jours, 30 par défaut — le temps de lire les derniers messages et documents.
 */
public record DelaiDeSuspensionApresLeSuivi(int jours) {

    public static final int JOURS_MINIMUM = 1;
    public static final int JOURS_MAXIMUM = 365;
    public static final int JOURS_PAR_DEFAUT = 30;

    public DelaiDeSuspensionApresLeSuivi {
        if (jours < JOURS_MINIMUM || jours > JOURS_MAXIMUM) {
            throw new RegleMetierViolee("refus.domaine.usager.delai-de-suspension-hors-bornes",
                    "Le délai de suspension après le suivi va de 1 à 365 jours.");
        }
    }

    public static DelaiDeSuspensionApresLeSuivi parDefaut() {
        return new DelaiDeSuspensionApresLeSuivi(JOURS_PAR_DEFAUT);
    }

    public Duration duree() {
        return Duration.ofDays(jours);
    }
}
