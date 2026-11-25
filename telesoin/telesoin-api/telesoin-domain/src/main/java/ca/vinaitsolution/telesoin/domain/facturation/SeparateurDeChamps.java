package ca.vinaitsolution.telesoin.domain.facturation;

/** Ce qui sépare les champs d'une ligne d'un fichier de facture (critère 9.1, ADR-0110). */
public enum SeparateurDeChamps {
    POINT_VIRGULE(';', ";"),
    VIRGULE(',', ","),
    TABULATION('\t', "tabulation"),
    BARRE_VERTICALE('|', "|");

    private final char signe;
    private final String enClair;

    SeparateurDeChamps(char signe, String enClair) {
        this.signe = signe;
        this.enClair = enClair;
    }

    public char signe() {
        return signe;
    }

    public String enClair() {
        return enClair;
    }
}
