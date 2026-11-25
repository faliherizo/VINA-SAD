package ca.vinaitsolution.telesoin.domain.facturation;

/** Ce qu'un nombre de la colonne du montant compte (critère 9.1, ADR-0110). */
public enum UniteDeMontant {
    DOLLARS(2),
    CENTS(0);

    private final int decimales;

    UniteDeMontant(int decimales) {
        this.decimales = decimales;
    }

    int decimales() {
        return decimales;
    }
}
