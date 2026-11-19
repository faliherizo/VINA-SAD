package ca.vinaitsolution.telesoin.domain.plan;

/**
 * État d'un élément du plan (problématique, objectif et moyens) dans une version (critère 4.2).
 *
 * <p>Un élément ne se retire jamais d'un plan : il cesse, avec son motif, ou il est atteint, avec le
 * résultat obtenu. C'est ce qui permet de lire, des années plus tard, pourquoi une intervention a pris
 * fin (critère 4.11).
 */
public enum EtatDeLElement {

    /** En cours : les moyens sont mis en œuvre. */
    ACTIF("Actif"),
    /** L'objectif est atteint; le résultat atteint est exigé. */
    ATTEINT("Atteint"),
    /** L'intervention a cessé avant d'atteindre l'objectif; le motif est exigé. */
    CESSE("Cessé");

    private final String enClair;

    EtatDeLElement(String enClair) {
        this.enClair = enClair;
    }

    /** L'état tel que l'écran le dit, sans s'en remettre à une couleur. */
    public String enClair() {
        return enClair;
    }
}
