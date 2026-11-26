package ca.vinaitsolution.telesoin.domain.journal;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;

/**
 * La période de dépôt des témoins du journal au coffre externe (Devis 16.14, ADR-0115, ADR-0135) : elle borne la
 * fenêtre pendant laquelle une réécriture de la fin de chaîne resterait sans témoin plus récent.
 *
 * <p>De cinq minutes à une heure. Plus court, l'ordonnanceur se chevaucherait avec son propre verrou (quatre
 * minutes); plus long, la fenêtre dépasserait celle que l'ADR-0115 a admise. Quinze minutes par défaut : la fenêtre
 * est divisée par quatre, et le coût reste celui d'une lecture d'en-tête par établissement et par passage tant que la
 * tête n'a pas bougé — un dépôt n'écrit que si la chaîne a avancé.
 */
public record PeriodeDesTemoins(Duration duree) {

    public static final Duration MINIMALE = Duration.ofMinutes(5);
    public static final Duration MAXIMALE = Duration.ofHours(1);
    public static final Duration PAR_DEFAUT = Duration.ofMinutes(15);

    public PeriodeDesTemoins {
        if (duree == null || duree.compareTo(MINIMALE) < 0 || duree.compareTo(MAXIMALE) > 0) {
            throw new RegleMetierViolee("refus.domaine.journal.periode-des-temoins-hors-bornes",
                    "La période de dépôt des témoins du journal se règle de 5 à 60 minutes.");
        }
    }

    public static PeriodeDesTemoins parDefaut() {
        return new PeriodeDesTemoins(PAR_DEFAUT);
    }
}
