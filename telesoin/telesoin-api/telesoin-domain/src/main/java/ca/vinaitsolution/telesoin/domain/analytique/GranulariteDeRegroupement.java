package ca.vinaitsolution.telesoin.domain.analytique;

/**
 * Comment un graphique regroupe les valeurs d'une colonne (critère 11.3, ADR-0139) : par valeur, ou, pour une colonne
 * datée, par jour, mois ou année. Fermée et codée : chaque granularité est une expression SQL de l'adaptateur.
 */
public enum GranulariteDeRegroupement {

    VALEUR,
    JOUR,
    MOIS,
    ANNEE;

    /** Vrai pour un découpage du calendrier, qui n'a de sens que sur une colonne datée. */
    public boolean estCalendaire() {
        return this != VALEUR;
    }
}
