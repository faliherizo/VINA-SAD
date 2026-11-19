package ca.vinaitsolution.telesoin.domain.conservation;

/** Ce que l'exécution a fait d'un élément approuvé : constaté par elle, jamais saisi. */
public enum IssueDeLEpuration {

    DETRUIT("Détruit"),
    EPARGNE("Épargné"),
    ECHEC("Échec");

    private final String libelle;

    IssueDeLEpuration(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }
}
