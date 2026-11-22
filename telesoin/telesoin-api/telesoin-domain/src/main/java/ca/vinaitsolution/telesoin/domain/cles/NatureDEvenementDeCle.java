package ca.vinaitsolution.telesoin.domain.cles;

/** Les étapes du cycle de vie d'une clé maîtresse que le registre consigne (Devis 16.10, ADR-0060). */
public enum NatureDEvenementDeCle {
    GENEREE("Générée"),
    PIVOTEE("Pivotée"),
    DETRUITE("Détruite");

    private final String libelle;

    NatureDEvenementDeCle(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }
}
