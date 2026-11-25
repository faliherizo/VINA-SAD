package ca.vinaitsolution.telesoin.domain.incident;

/**
 * Ce qu'on peut dire d'un incident au regard du délai de rétablissement de sa gravité (Contrat 10.19.03; ADR-0100).
 */
public enum RespectDeLaCible {
    /** Rétabli dans le délai. */
    RESPECTEE,
    /** Rétabli après le délai, ou toujours en cours au-delà. */
    DEPASSEE,
    /** En cours, et encore dans le délai. */
    EN_COURS,
    /** Aucun délai en heures d'horloge pour cette gravité : rien n'est calculé (Q-14.2). */
    SANS_CIBLE
}
