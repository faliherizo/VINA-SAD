package ca.vinaitsolution.telesoin.domain.facturation;

/** Ce qu'une colonne d'un fichier de facture peut porter (critère 9.1, ADR-0110). */
public enum ChampDeFacture {
    NAM(true),
    DATE(true),
    SERVICE(true),
    QUANTITE(true),
    MONTANT(true),
    UNITE(false),
    PRESTATAIRE(false);

    private final boolean obligatoire;

    ChampDeFacture(boolean obligatoire) {
        this.obligatoire = obligatoire;
    }

    public boolean obligatoire() {
        return obligatoire;
    }
}
