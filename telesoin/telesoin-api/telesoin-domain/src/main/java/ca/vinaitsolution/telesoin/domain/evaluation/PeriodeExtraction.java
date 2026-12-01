package ca.vinaitsolution.telesoin.domain.evaluation;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;

/**
 * Fenêtre temporelle d'une extraction. Les deux bornes sont obligatoires.
 *
 * <p>Refuser « tout depuis le début » n'est pas une limitation arbitraire : à l'échelle du projet,
 * cette demande est rarement le besoin réel et toujours coûteuse. Exiger une période force à nommer
 * ce que l'on cherche, et borne le volume produit.
 */
public record PeriodeExtraction(Instant debut, Instant fin) {

    private static final Duration DUREE_MAXIMALE = Duration.ofDays(460);

    public PeriodeExtraction {
        if (debut == null || fin == null) {
            throw new RegleMetierViolee("refus.domaine.evaluation.extraction-exige-periode-dates-debut-fin-obligatoires",
                    "Une extraction exige une période : les dates de début et de fin sont obligatoires.");
        }
        if (fin.isBefore(debut)) {
            throw new RegleMetierViolee("refus.domaine.evaluation.fin-periode-peut-preceder-debut",
                    "La fin de la période ne peut pas précéder son début.");
        }
        if (Duration.between(debut, fin).compareTo(DUREE_MAXIMALE) > 0) {
            throw new RegleMetierViolee("refus.domaine.evaluation.periode-demandee-depasse-jours-decoupez-extraction",
                    "La période demandée dépasse {{dureeMaximale}} jours ; découpez l'extraction.",
                    ParametreDeRefus.texte("dureeMaximale", String.valueOf(DUREE_MAXIMALE.toDays())));
        }
    }

    public long joursCouverts() {
        return Duration.between(debut, fin).toDays();
    }
}
