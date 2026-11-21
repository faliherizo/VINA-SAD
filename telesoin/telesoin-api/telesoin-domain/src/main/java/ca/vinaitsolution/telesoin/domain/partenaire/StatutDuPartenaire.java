package ca.vinaitsolution.telesoin.domain.partenaire;

/**
 * Statut d'un partenaire au répertoire (critère 8.1 du Devis, ADR-0047). Le code lit chaque valeur : un
 * partenaire suspendu ne reçoit plus d'orientation et son portail se ferme, mais ses mandats, ses échanges et
 * ses versions restent lisibles. Ce n'est pas une liste de l'établissement.
 */
public enum StatutDuPartenaire {
    ACTIF("Actif"),
    SUSPENDU("Suspendu");

    private final String libelle;

    StatutDuPartenaire(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }
}
