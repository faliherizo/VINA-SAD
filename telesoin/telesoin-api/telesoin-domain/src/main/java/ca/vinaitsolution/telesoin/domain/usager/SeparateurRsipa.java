package ca.vinaitsolution.telesoin.domain.usager;

/** Ce qui sépare les colonnes d'un fichier exporté du RSIPA (ADR-0177); il se déclare au format. */
public enum SeparateurRsipa {
    POINT_VIRGULE(';'),
    VIRGULE(','),
    TABULATION('\t'),
    BARRE_VERTICALE('|');

    private final char signe;

    SeparateurRsipa(char signe) {
        this.signe = signe;
    }

    char signe() {
        return signe;
    }
}
