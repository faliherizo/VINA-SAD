package ca.vinaitsolution.telesoin.domain.chronologie;

/**
 * Pourquoi une rubrique du dossier ne figure pas dans un export (critère 3.8 du Devis, ADR-0054).
 *
 * <p>Une rubrique absente sans raison donnée ferait croire à un dossier vide là où il n'est que caché :
 * l'archive dit toujours ce qu'elle ne contient pas, et pourquoi.
 */
public enum RaisonDExclusion {
    MODULE_INACTIF("Le module qui tient cette rubrique n'est pas offert par l'établissement."),
    DROIT_MANQUANT("La personne qui exporte n'a pas le droit de lire cette rubrique."),
    NON_TENUE("L'application ne tient pas encore cette rubrique.");

    private final String libelle;

    RaisonDExclusion(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }
}
