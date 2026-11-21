package ca.vinaitsolution.telesoin.domain.debit;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;

/** Fenêtre de comptage d'un quota : de {@code debut} inclus à {@code fin} exclue. */
public record FenetreDeQuota(Instant debut, Instant fin) {

    public FenetreDeQuota {
        if (debut == null || fin == null || !fin.isAfter(debut)) {
            throw new RegleMetierViolee("Une fenêtre de quota finit après son début.");
        }
    }
}
