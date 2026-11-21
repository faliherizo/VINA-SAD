package ca.vinaitsolution.telesoin.domain.intervention;

/**
 * Où en est un brouillon de note d'intervention (critère 4.5 du Devis, ADR-0057) : en cours, puis inscrit
 * en note ou supprimé par son auteur — l'un ou l'autre, une fois, sans retour.
 */
public enum StatutDeBrouillon {
    EN_COURS,
    INSCRIT,
    SUPPRIME
}
