package ca.vinaitsolution.telesoin.domain.usager;

import java.math.BigDecimal;

/**
 * La période à laquelle se rapporte un nombre d'heures autorisées (addenda 1, Q27; ADR-0174) : tant d'heures par
 * semaine, ou par mois. Une unité de mesure, non une liste de l'établissement : le plafond de chacune est celui du
 * calendrier.
 */
public enum Periodicite {

    /** Par semaine : au plus 168 heures. */
    SEMAINE(new BigDecimal("168")),
    /** Par mois : au plus 744 heures, celles d'un mois de 31 jours. */
    MOIS(new BigDecimal("744"));

    private final BigDecimal plafond;

    Periodicite(BigDecimal plafond) {
        this.plafond = plafond;
    }

    /** Le nombre d'heures que compte la période : on n'en autorise pas davantage. */
    public BigDecimal plafond() {
        return plafond;
    }
}
