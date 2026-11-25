package ca.vinaitsolution.telesoin.domain.billetterie;

/**
 * Les quatre niveaux de priorité d'une demande d'intervention (Contrat 10.19.01; ADR-0105). Le niveau est attribué
 * par le service de soutien selon la gravité et l'impact; le demandeur en déclare un à l'ouverture, qui oriente la
 * qualification sans la lier. Seuls les niveaux 1 et 2 sont des urgences (Contrat 10.19.02).
 */
public enum PrioriteDeSoutien {
    P1("Solution inopérante, ou intégrité des données compromise"),
    P2("Fonction ou module essentiel inopérant, ou sauvegarde et récupération touchées"),
    P3("Fonction non essentielle inopérante ou non conforme, avec contournement acceptable"),
    P4("Autre problème ou demande d'information");

    private final String definition;

    PrioriteDeSoutien(String definition) {
        this.definition = definition;
    }

    /** Le résumé de la définition du Contrat 10.19.01, montré au demandeur qui choisit. */
    public String definition() {
        return definition;
    }

    /** Vrai pour les niveaux qui donnent droit à une intervention hors des heures de soutien (10.19.02). */
    public boolean estUrgente() {
        return this == P1 || this == P2;
    }
}
