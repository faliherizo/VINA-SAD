package ca.vinaitsolution.telesoin.domain.continuite;

/**
 * Ce que porte un intervenant et qu'un transfert de charge déplace (critère 5.12, ADR-0044). La liste suit
 * le code — chaque nature a son module et son adaptateur —, non l'organisation : ce n'est pas une liste
 * métier à administrer.
 */
public enum NatureDeCharge {
    /** Occurrence à venir d'une intervention planifiée : visite, appel, téléconsultation, rendez-vous. */
    OCCURRENCE("Intervention planifiée"),
    /** Tâche ouverte de suivi. */
    TACHE("Tâche"),
    /** Demande de services ouverte qui lui est confiée. */
    DEMANDE("Demande de services"),
    /** Plan d'intervention dont un élément actif lui est confié (ADR-0058). */
    PLAN("Plan d'intervention"),
    /** Épisode de suivi de l'usager, qui suit l'intervenant qui reçoit dans son équipe (ADR-0058). */
    SUIVI("Épisode de suivi");

    private final String libelle;

    NatureDeCharge(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }
}
