package ca.vinaitsolution.telesoin.domain.conservation;

/** Ce que l'exécution a fait d'un élément approuvé : constaté par elle, jamais saisi. */
public enum IssueDeLEpuration {

    DETRUIT("Détruit"),
    /** Le dossier est scellé dans un paquet d'archive et passe en lecture seule (ADR-0092). */
    ARCHIVE("Archivé"),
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
