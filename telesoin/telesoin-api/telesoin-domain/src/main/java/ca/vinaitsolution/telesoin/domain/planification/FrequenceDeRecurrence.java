package ca.vinaitsolution.telesoin.domain.planification;

/**
 * Fréquence d'une règle de récurrence (critère 5.2, ADR-0040), reprise de la propriété {@code FREQ} de la
 * RFC 5545 (iCalendar). Énumération technique, non liste métier : le calcul des occurrences en dépend, et
 * un établissement n'en ajoute pas sans livraison.
 */
public enum FrequenceDeRecurrence {

    /** Tous les n jours. */
    QUOTIDIENNE("DAILY"),
    /** Toutes les n semaines, certains jours. */
    HEBDOMADAIRE("WEEKLY");

    private final String rfc5545;

    FrequenceDeRecurrence(String rfc5545) {
        this.rfc5545 = rfc5545;
    }

    /** La valeur de {@code FREQ} dans une règle iCalendar. */
    public String rfc5545() {
        return rfc5545;
    }
}
