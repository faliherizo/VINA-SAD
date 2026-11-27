package ca.vinaitsolution.telesoin.domain.analytique;

/**
 * La forme d'un graphique de tableau de bord (critère 11.3, ADR-0139).
 *
 * <p>Fermée et codée : chaque type est un rendu de l'écran et une règle de lecture — combien de points il montre, et
 * s'il regroupe ses valeurs par une colonne. Un type ajouté sans son rendu ne montrerait rien.
 */
public enum TypeDeGraphique {

    /** Une barre par groupe, dans l'ordre des groupes. */
    BARRES(50),
    /** Une ligne qui suit un axe ordonné : jours, mois, années ou nombres. */
    LIGNES(400),
    /** Les parts d'un tout : les plus grandes, et le reste réuni en « autres ». */
    ANNEAU(DonneesDeGraphique.PARTS_AU_PLUS),
    /** Une seule valeur, sans regroupement. */
    INDICATEUR(1);

    private final int pointsAuPlus;

    TypeDeGraphique(int pointsAuPlus) {
        this.pointsAuPlus = pointsAuPlus;
    }

    /** Ce que le graphique montre au plus; au-delà, il le dit. */
    public int pointsAuPlus() {
        return pointsAuPlus;
    }

    public boolean regroupe() {
        return this != INDICATEUR;
    }
}
