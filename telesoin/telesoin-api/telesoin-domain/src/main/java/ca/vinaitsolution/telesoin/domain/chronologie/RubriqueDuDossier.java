package ca.vinaitsolution.telesoin.domain.chronologie;

/**
 * Les rubriques du dossier d'un usager que la chronologie et l'historique savent lire (critères 3.4 et
 * 3.6 du Devis, ADR-0042).
 *
 * <p>Une valeur par source de données existante, non une liste de l'établissement : chacune correspond
 * à un port de lecture codé, et une rubrique ajoutée sans source ne montrerait rien. Les libellés sont
 * ceux des écrans qui tiennent ces données.
 */
public enum RubriqueDuDossier {
    NOTE_D_INTERVENTION("Note d'intervention"),
    FICHE_DE_FORMULAIRE("Fiche de formulaire"),
    PLAN_D_INTERVENTION("Plan d'intervention"),
    DEMANDE_DE_SERVICES("Demande de services"),
    INTERVENTION_PLANIFIEE("Intervention planifiée"),
    SERVICE_RENDU("Service rendu"),
    CONSENTEMENT("Consentement"),
    PROBLEME_DE_SANTE("Problème de santé"),
    ALLERGIE("Allergie"),
    MEDICATION("Médication"),
    CONSULTATION("Consultation"),
    MESURE("Mesure"),
    ALERTE("Alerte"),
    AIDE_A_L_INTERPRETATION("Aide à l'interprétation"),
    FICHE_USAGER("Fiche de l'usager");

    private final String libelle;

    RubriqueDuDossier(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }
}
