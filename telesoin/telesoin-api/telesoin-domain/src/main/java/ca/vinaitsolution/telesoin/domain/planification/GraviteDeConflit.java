package ca.vinaitsolution.telesoin.domain.planification;

/**
 * Ce qu'un conflit d'assignation provoque (critère 5.3, ADR-0040), selon la règle que l'établissement
 * configure. Énumération technique : le contrôle en dépend, et les deux réponses sont celles que le Devis
 * nomme — signaler ou empêcher.
 */
public enum GraviteDeConflit {

    /** L'assignation passe si quelqu'un l'accepte en disant pourquoi; le motif est consigné. */
    AVERTISSEMENT,
    /** L'assignation est refusée. */
    BLOCAGE
}
