package ca.vinaitsolution.telesoin.domain.conservation;

/**
 * Fait dont court une durée de conservation (Devis 16.19, ADR-0036). Chaque valeur est une date que
 * le code sait lire dans les données de l'établissement; une valeur ajoutée ne serait datée par rien.
 *
 * <p>Le décès n'y figure pas : la plateforme ne le consigne pas, et une règle qui en partirait ne
 * pourrait jamais échoir — ou échoirait sur une date inventée.
 */
public enum PointDeDepart {

    INSCRIPTION("Inscription de l'usager"),
    DERNIERE_ACTIVITE("Dernière activité au dossier de l'usager"),
    FIN_DU_DERNIER_EPISODE("Fin du dernier épisode de suivi"),
    DATE_DE_L_ENTREE("Date de l'entrée du journal"),
    DATE_DU_DEPOT("Dépôt de la pièce jointe");

    private final String libelle;

    PointDeDepart(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }
}
