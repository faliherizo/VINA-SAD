package ca.vinaitsolution.telesoin.domain.identite;

/**
 * Pourquoi un compte est suspendu, et non simplement désactivé (US-647, ADR-0244) : une suspension a une cause qui
 * peut cesser, et sa levée rend le compte tel qu'il était. La désactivation par l'administration, elle, n'a pas de
 * motif typé et ne se lève pas d'elle-même.
 */
public enum MotifDeSuspension {

    /**
     * Les deux dossiers d'une fusion avaient chacun un compte d'usager : celui du dossier versé est suspendu, celui du
     * dossier conservé demeure. L'annulation de la fusion lève la suspension.
     */
    FUSION_DE_DOSSIERS,

    /**
     * Le dernier épisode de suivi de la fiche est clos depuis le délai que l'établissement retient (US-645, 30 jours par
     * défaut) : le compte d'un usager qui n'est plus suivi ne reste pas ouvert. La réinscription — un nouvel épisode —
     * le réactive sans nouvelle invitation.
     */
    FIN_DU_SUIVI,

    /**
     * Le système source a signalé le décès de l'usager (ADT, {@code DECES}, US-645) : le compte est suspendu sans délai
     * et ses invitations révoquées. Seule l'annulation du signalement par sa source lève la suspension.
     */
    DECES,

    /**
     * Une inaptitude est consignée à la fiche de l'usager (US-646, ADR-0263) : son compte est suspendu, son représentant
     * agit pour lui par son propre compte. Seule la levée de l'inaptitude lève la suspension. Les invitations des proches
     * restent : c'est par l'une d'elles que le représentant peut recevoir son compte.
     */
    INAPTITUDE;

    /**
     * Vrai si la suspension révoque aussi les invitations des proches de la fiche, et non seulement celles de l'usager.
     * Le décès, la fin du suivi et la fusion ferment tout l'accès au dossier; l'inaptitude ne ferme que celui de
     * l'usager.
     */
    public boolean revoqueLesInvitationsDesProches() {
        return this != INAPTITUDE;
    }
}
