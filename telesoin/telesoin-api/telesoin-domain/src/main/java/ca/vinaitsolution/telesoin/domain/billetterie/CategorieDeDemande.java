package ca.vinaitsolution.telesoin.domain.billetterie;

/**
 * Catégories de la qualification d'une demande de soutien (processus de soutien, 12 § 1, étape 2; ADR-0105) :
 * celles du service de soutien du fournisseur, communes à tous les établissements, et non une liste que chacun
 * administre — la file du soutien les lit toutes ensemble.
 */
public enum CategorieDeDemande {
    UTILISATION("Question d'utilisation"),
    ANOMALIE("Anomalie de l'application"),
    INCIDENT("Incident de service"),
    SECURITE("Sécurité ou confidentialité");

    private final String libelle;

    CategorieDeDemande(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }
}
