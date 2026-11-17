package ca.vinaitsolution.telesoin.domain.sante;

/**
 * Nature de la substance en cause.
 *
 * <p>La catégorie {@link #MEDICAMENT} n'est pas décorative : c'est elle qui permet de rapprocher une
 * allergie d'une ligne de médication qu'on s'apprête à consigner (règle M6). Sans catégorie, il
 * faudrait comparer « arachide » à chaque produit du répertoire.
 */
public enum CategorieAllergie {
    MEDICAMENT("Médicament"),
    ALIMENT("Aliment"),
    ENVIRONNEMENT("Environnement"),
    AUTRE("Autre");

    private final String libelle;

    CategorieAllergie(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }
}
