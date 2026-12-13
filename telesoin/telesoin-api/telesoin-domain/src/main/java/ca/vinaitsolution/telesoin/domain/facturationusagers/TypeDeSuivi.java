package ca.vinaitsolution.telesoin.domain.facturationusagers;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Le type de suivi d'un épisode pour la facturation (bordereau, items 11 et 12; US-630, ADR-0250).
 *
 * <p>Court terme : un suivi déclaré pour une durée d'une semaine à trois mois. Long terme : tout autre suivi, et tout
 * suivi sans durée déclarée.
 */
public enum TypeDeSuivi {

    COURT_TERME,
    LONG_TERME;

    /** Durée minimale d'un suivi court terme, en jours. */
    public static final int JOURS_MINIMUM_DU_COURT_TERME = 7;

    /** Durée maximale d'un suivi court terme, en mois. */
    public static final int MOIS_MAXIMUM_DU_COURT_TERME = 3;

    /** Le type que la durée prévue désigne : court terme de 7 jours à 3 mois, long terme sinon. */
    public static TypeDeSuivi deduit(LocalDate debut, LocalDate finPrevue) {
        boolean uneSemaineAuMoins = ChronoUnit.DAYS.between(debut, finPrevue) >= JOURS_MINIMUM_DU_COURT_TERME;
        boolean troisMoisAuPlus = !finPrevue.isAfter(debut.plusMonths(MOIS_MAXIMUM_DU_COURT_TERME));
        return uneSemaineAuMoins && troisMoisAuPlus ? COURT_TERME : LONG_TERME;
    }

    /**
     * Le jour à partir duquel un suivi court terme, commencé ce jour-là, dépasse trois mois. Il devient long terme à
     * partir du mois suivant ce jour (B.2).
     */
    public static LocalDate depassementDuCourtTerme(LocalDate debut) {
        return debut.plusMonths(MOIS_MAXIMUM_DU_COURT_TERME).plusDays(1);
    }
}
