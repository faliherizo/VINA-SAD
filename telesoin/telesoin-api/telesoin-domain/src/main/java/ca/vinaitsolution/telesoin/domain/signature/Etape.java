package ca.vinaitsolution.telesoin.domain.signature;

/**
 * Les trois étapes de la signature d'un document, dans leur ordre (ADR-0041) : liste fermée, propre au
 * code — ce que chaque étape exige se configure par la règle, non par cette liste.
 */
public enum Etape {
    /** L'auteur signe son document. */
    SIGNATURE,
    /** Une autre personne, du rôle exigé, cosigne après l'auteur. */
    COSIGNATURE,
    /** Une autre personne, du rôle exigé, approuve en dernier. */
    APPROBATION
}
