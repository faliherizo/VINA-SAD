package ca.vinaitsolution.telesoin.domain.analytique;

/**
 * Ce qu'un graphique mesure dans chaque groupe (critère 11.3, ADR-0139) : le nombre de lignes, ou une fonction d'une
 * colonne numérique. Fermé et codé : chaque agrégat est une fonction SQL écrite par l'adaptateur.
 */
public enum AgregatDeMesure {

    COMPTE(false, true),
    SOMME(true, true),
    MOYENNE(true, false),
    MINIMUM(true, false),
    MAXIMUM(true, false);

    private final boolean porteSurUneColonne;
    private final boolean seCumule;

    AgregatDeMesure(boolean porteSurUneColonne, boolean seCumule) {
        this.porteSurUneColonne = porteSurUneColonne;
        this.seCumule = seCumule;
    }

    /** Faux pour le compte des lignes; vrai pour une fonction d'une colonne numérique. */
    public boolean porteSurUneColonne() {
        return porteSurUneColonne;
    }

    /** Vrai si les valeurs des groupes s'additionnent en un tout : ce qu'un anneau exige. */
    public boolean seCumule() {
        return seCumule;
    }
}
