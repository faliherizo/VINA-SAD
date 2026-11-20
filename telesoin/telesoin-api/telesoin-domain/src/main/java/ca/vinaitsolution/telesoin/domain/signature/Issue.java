package ca.vinaitsolution.telesoin.domain.signature;

/** L'issue d'un acte de signature : liste fermée, propre au code (ADR-0041). */
public enum Issue {
    /** L'étape est accomplie. */
    ACCORDEE,
    /** La personne refuse de cosigner ou d'approuver, motif à l'appui. */
    REFUSEE
}
