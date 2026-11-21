package ca.vinaitsolution.telesoin.domain.partenaire;

/**
 * Ce dont le portail avise le partenaire (critère 8.6 du Devis, ADR-0047) : nouvelles demandes,
 * modifications, échéances et actions requises. Chaque nature est un fait que le code reconnaît et date; ce
 * n'est pas une liste de l'établissement.
 */
public enum NatureDAvis {
    NOUVELLE_DEMANDE("Nouvelle demande à accepter ou à refuser", true),
    DEMANDE_RETIREE("Demande retirée par l'établissement", false),
    MANDAT_TERMINE("Mandat terminé par l'établissement", false),
    MESSAGE_RECU("Message de l'établissement", true),
    SIGNALEMENT_PRIS_EN_CHARGE("Signalement pris en charge par l'établissement", false),
    ECHEANCE_DE_LA_DEMANDE("Échéance d'une demande confiée", true),
    FIN_D_ENTENTE("Fin prochaine d'une entente", false);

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
