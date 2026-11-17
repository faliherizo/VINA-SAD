package ca.vinaitsolution.telesoin.domain.journal;

/** Ce que la vérification de la chaîne constate à l'endroit où elle se rompt (ADR-0013). */
public enum MotifDeRupture {

    CONTENU_ALTERE("Le contenu de l'entrée ne correspond plus à son empreinte : elle a été modifiée."),
    CHAINAGE_ROMPU("L'entrée ne désigne pas l'empreinte de celle qui la précède : "
            + "l'entrée précédente a été modifiée ou remplacée."),
    ENTREE_MANQUANTE("Une ou plusieurs entrées manquent juste avant celle-ci."),
    FIN_TRONQUEE("Les dernières entrées du journal manquent.");

    private final String libelle;

    MotifDeRupture(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }
}
