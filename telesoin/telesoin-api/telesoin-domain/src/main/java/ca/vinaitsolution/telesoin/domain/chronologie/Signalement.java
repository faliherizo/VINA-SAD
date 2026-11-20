package ca.vinaitsolution.telesoin.domain.chronologie;

/**
 * Ce qu'un élément de la chronologie doit faire voir d'emblée (critères 3.6 et 4.6 du Devis, ADR-0042) :
 * une note tardive, une note ou une fiche corrigée et sa correction, une intervention annulée.
 *
 * <p>Chaque signalement est calculé par la source à partir de ses propres règles — le seuil de la note
 * tardive, le lien de correction, l'annulation motivée —; la chronologie ne fait que le porter.
 */
public enum Signalement {
    TARDIVE("Note tardive"),
    RECTIFIEE("Rectifiée depuis"),
    RECTIFICATION("Rectification"),
    CORRIGEE("Corrigée depuis"),
    CORRECTION("Correction"),
    ANNULEE("Annulée");

    private final String libelle;

    Signalement(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }
}
