package ca.vinaitsolution.telesoin.domain.partenaire;

/**
 * Ce dont le portail avise le partenaire (critère 8.6 du Devis, ADR-0047) : nouvelles demandes,
 * modifications, échéances et actions requises. Les modifications de l'établissement sur ce qui lui est confié
 * — priorité ou échéance de la demande, pièce partagée ou retirée, décision sur un dépôt ou un service déclaré,
 * plan partagé modifié — s'y ajoutent par {@link ModificationAAviser} (US-617, ADR-0218). Un refus ou une
 * contestation attend un geste : redéposer, ou répondre au motif. Chaque nature est un fait que le code reconnaît
 * et date; ce n'est pas une liste de l'établissement.
 */
public enum NatureDAvis {
    NOUVELLE_DEMANDE("Nouvelle demande à accepter ou à refuser", true),
    DEMANDE_RETIREE("Demande retirée par l'établissement", false),
    MANDAT_TERMINE("Mandat terminé par l'établissement", false),
    MESSAGE_RECU("Message de l'établissement", true),
    SIGNALEMENT_PRIS_EN_CHARGE("Signalement pris en charge par l'établissement", false),
    ECHEANCE_DE_LA_DEMANDE("Échéance d'une demande confiée", true),
    FIN_D_ENTENTE("Fin prochaine d'une entente", false),
    PRIORITE_DE_LA_DEMANDE_MODIFIEE("Priorité d'une demande confiée modifiée", false),
    ECHEANCE_DE_LA_DEMANDE_MODIFIEE("Échéance d'une demande confiée modifiée", false),
    PIECE_PARTAGEE("Pièce partagée par l'établissement", false),
    PIECE_RETIREE_DU_PARTAGE("Pièce retirée du partage par l'établissement", false),
    DEPOT_ACCEPTE("Pièce déposée acceptée par l'établissement", false),
    DEPOT_REFUSE("Pièce déposée refusée par l'établissement", true),
    SERVICE_DECLARE_RECONNU("Service déclaré reconnu par l'établissement", false),
    SERVICE_DECLARE_CONTESTE("Service déclaré contesté par l'établissement", true),
    PLAN_PARTAGE_MODIFIE("Plan partagé modifié par l'établissement", false);

    private final String libelle;
    private final boolean actionRequise;

    NatureDAvis(String libelle, boolean actionRequise) {
        this.libelle = libelle;
        this.actionRequise = actionRequise;
    }

    public String libelle() {
        return libelle;
    }

    /** Vrai si l'avis attend un geste du partenaire, et non une simple lecture. */
    public boolean actionRequise() {
        return actionRequise;
    }
}
