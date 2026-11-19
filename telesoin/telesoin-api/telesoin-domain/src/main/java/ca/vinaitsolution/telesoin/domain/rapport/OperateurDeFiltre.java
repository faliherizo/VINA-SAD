package ca.vinaitsolution.telesoin.domain.rapport;

/**
 * Comparaisons qu'un filtre de rapport sait faire (critère 11.2 du Devis, ADR-0034).
 *
 * <p>Fermées et codées : chacune est une règle que {@link FiltreDeColonne} applique à une cellule, et une
 * comparaison ajoutée par l'établissement ne serait appliquée par aucun code. « Contient » et « égal »
 * valent pour toute colonne; « au moins » et « au plus » comparent des nombres et ne s'acceptent que sur
 * une colonne numérique.
 */
public enum OperateurDeFiltre {
    CONTIENT(false),
    EGAL(false),
    AU_MOINS(true),
    AU_PLUS(true);

    private final boolean numerique;

    OperateurDeFiltre(boolean numerique) {
        this.numerique = numerique;
    }

    /** Vrai si la comparaison n'a de sens que sur une colonne entière ou décimale. */
    public boolean estNumerique() {
        return numerique;
    }
}
