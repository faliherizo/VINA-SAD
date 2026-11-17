package ca.vinaitsolution.telesoin.domain.protocole;

/** Unité de mesure canonique. Deux valeurs d'unités différentes ne sont jamais comparables. */
public enum Unite {
    KILOGRAMME("kg"),
    DEGRE_CELSIUS("°C"),
    POURCENTAGE("%"),
    PAR_MINUTE("/min"),
    MILLIMETRE_MERCURE("mmHg"),
    MILLIMOLE_PAR_LITRE("mmol/L"),
    SANS_UNITE("");

    private final String symbole;

    Unite(String symbole) {
        this.symbole = symbole;
    }

    public String symbole() {
        return symbole;
    }
}
