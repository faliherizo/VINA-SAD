package ca.vinaitsolution.telesoin.domain.travaux;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;

/**
 * Le début et la fin d'une fenêtre de travaux (ADR-0187). Une fenêtre dure au plus 12 heures : au-delà, ce ne sont
 * plus des travaux annoncés, c'est une interruption qui se gère comme un incident.
 */
public record PlageDeTravaux(Instant debut, Instant fin) {

    /** Durée maximale d'une fenêtre, la règle reprise d'Urgences-santé. */
    public static final Duration DUREE_MAXIMALE = Duration.ofHours(12);

    public PlageDeTravaux {
        if (debut == null || fin == null || !fin.isAfter(debut)) {
            throw new RegleMetierViolee("refus.domaine.travaux.fin-apres-debut",
                    "Une fenêtre de travaux a un début et une fin, qui suit le début.");
        }
        if (Duration.between(debut, fin).compareTo(DUREE_MAXIMALE) > 0) {
            throw new RegleMetierViolee("refus.domaine.travaux.duree-maximale",
                    "Une fenêtre de travaux dure au plus {{heures}} heures.",
                    ParametreDeRefus.nombre("heures", DUREE_MAXIMALE.toHours()));
        }
    }

    public long dureeEnMinutes() {
        return Duration.between(debut, fin).toMinutes();
    }

    /** Les minutes de la fenêtre qui tombent dans le mois donné, au calendrier du fuseau. */
    public long minutesDans(YearMonth mois, ZoneId fuseau) {
        Instant ouverture = mois.atDay(1).atStartOfDay(fuseau).toInstant();
        Instant fermeture = mois.plusMonths(1).atDay(1).atStartOfDay(fuseau).toInstant();
        Instant depuis = debut.isAfter(ouverture) ? debut : ouverture;
        Instant jusqua = fin.isBefore(fermeture) ? fin : fermeture;
        return jusqua.isAfter(depuis) ? Duration.between(depuis, jusqua).toMinutes() : 0;
    }

    public boolean contient(Instant instant) {
        return !instant.isBefore(debut) && instant.isBefore(fin);
    }
}
