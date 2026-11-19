package ca.vinaitsolution.telesoin.domain.conservation;

/** Où en est une proposition d'épuration, calculé de sa décision : jamais saisi. */
public enum SituationDeLEpuration {

    EN_ATTENTE("En attente d'approbation"),
    APPROUVEE("Approuvée et exécutée"),
    REFUSEE("Refusée");

    private final String libelle;

    SituationDeLEpuration(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }
}
