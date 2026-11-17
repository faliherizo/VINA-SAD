package ca.vinaitsolution.telesoin.domain.plateforme;

/** Où en est un établissement au regard de l'autorisation d'utiliser l'IA, un jour donné. */
public enum SituationDeLIa {
    /** Une autorisation est en vigueur. */
    AUTORISEE,
    /** Aucune autorisation en vigueur, et aucun module d'IA activé : rien n'est utilisé. */
    NON_AUTORISEE,
    /**
     * Continuité (migration 035) : le module d'IA était actif avant le registre, et aucune
     * autorisation n'a encore été inscrite. L'usage se poursuit, signalé à l'exploitation et à
     * l'établissement, jusqu'à la première inscription; il n'est jamais présenté comme autorisé.
     */
    ACTIVE_SANS_AUTORISATION_ENREGISTREE,
    /** Le registre existe, mais plus aucune autorisation n'y est en vigueur : l'usage est refusé. */
    SUSPENDUE
}
