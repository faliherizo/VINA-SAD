package ca.vinaitsolution.telesoin.domain.questionnaire;

/**
 * Où en est une saisie progressive (critère 4.5 du Devis) : en cours, puis finalisée en fiche ou
 * abandonnée — l'une ou l'autre, une fois, sans retour.
 */
public enum StatutDeSaisie {
    EN_COURS,
    FINALISEE,
    ABANDONNEE
}
