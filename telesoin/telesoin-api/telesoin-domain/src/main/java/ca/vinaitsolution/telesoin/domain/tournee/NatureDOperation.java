package ca.vinaitsolution.telesoin.domain.tournee;

/**
 * Ce qu'une saisie faite hors ligne sur l'appareil de l'intervenant demande au serveur (critères 6.8 et 6.9
 * du Devis, ADR-0050). Énumération technique : chaque nature est rejouée par un cas d'utilisation codé — la
 * confirmation du service rendu (ADR-0043), la note d'intervention (ADR-0039) ou le formulaire (ADR-0118) — et n'est pas une liste que
 * l'établissement étend.
 */
public enum NatureDOperation {

    /** Confirmation, par l'intervenant assigné, du service rendu d'une occurrence (critère 7.6). */
    CONFIRMATION_DE_SERVICE(true),
    /** Note d'intervention consignée au dossier de l'usager visité (critère 4.1); en ajout seul. */
    NOTE_D_INTERVENTION(false),
    /** Formulaire de l'intervenant rempli pendant la visite (critère 4.9, ADR-0118); en ajout seul. */
    FORMULAIRE(false);

    private final boolean versionnee;

    NatureDOperation(boolean versionnee) {
        this.versionnee = versionnee;
    }

    /**
     * Vrai si la saisie porte sur un état qui a une version : la confirmation remplace « rien » par un
     * service rendu, et ne vaut que si personne ne l'a fait depuis le téléchargement. Une note s'ajoute à
     * côté des autres et ne remplace rien : elle n'entre jamais en conflit de version.
     */
    public boolean estVersionnee() {
        return versionnee;
    }
}
