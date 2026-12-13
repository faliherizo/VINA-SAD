package ca.vinaitsolution.telesoin.domain.identite;

/**
 * Comment l'identité du titulaire a été vérifiée avant de réinitialiser son second facteur (US-645, ADR-0244). Le
 * journal le retient : il dira, pour chaque réinitialisation, sur quoi le personnel s'est appuyé.
 */
public enum ModeDeVerificationDIdentite {

    /** En personne, pièce d'identité avec photo examinée par la personne qui fait le geste. */
    EN_PERSONNE,

    /** Par les questions de récupération que le titulaire a rédigées, toutes répondues juste. */
    QUESTIONS_VERIFIEES
}
