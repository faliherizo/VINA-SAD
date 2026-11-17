package ca.vinaitsolution.telesoin.domain.sante;

/** Où en est une allergie consignée, après relecture éventuelle. */
public enum StatutAllergie {
    /** Consignée et tenue pour vraie. */
    CONFIRMEE("Confirmée"),
    /**
     * Écartée après investigation — un bilan allergologique, une réintroduction supervisée.
     *
     * <p>Elle demeure au dossier : une allergie infirmée est un fait, et l'effacer ferait
     * reconsigner la même suspicion au prochain épisode.
     */
    INFIRMEE("Infirmée"),
    /** Requalifiée : intolérance plutôt qu'allergie, ou criticité revue. */
    REQUALIFIEE("Requalifiée");

    private final String libelle;

    StatutAllergie(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }

    /** Faut-il en tenir compte avant d'administrer quelque chose ? */
    public boolean estOpposable() {
        return this != INFIRMEE;
    }
}
