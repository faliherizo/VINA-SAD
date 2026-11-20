package ca.vinaitsolution.telesoin.domain.signature;

/** Où en est la signature d'un document : liste fermée, calculée, jamais saisie (ADR-0041). */
public enum EtatDeSignature {
    /** Aucune signature, et la règle n'en exige pas. */
    NON_SIGNE,
    /** Aucune signature, et la règle en exige une. */
    A_SIGNER,
    /** Signé par l'auteur; la cosignature exigée n'est pas encore donnée. */
    EN_ATTENTE_DE_COSIGNATURE,
    /** Signé (et cosigné s'il le fallait); l'approbation exigée n'est pas encore donnée. */
    EN_ATTENTE_D_APPROBATION,
    /** Toutes les étapes exigées sont accomplies. */
    SIGNE,
    /** Une cosignature ou une approbation a été refusée : le document se corrige par ajout. */
    REFUSE;

    /** L'état d'un document qui n'a pas encore été signé, selon ce que la règle exige. */
    public static EtatDeSignature avantSignature(ExigencesDeSignature exigences) {
        return exigences.signatureRequise() ? A_SIGNER : NON_SIGNE;
    }

    /** Vrai dès que l'auteur a signé : le document ne se modifie plus, il se corrige par ajout. */
    public boolean estSigne() {
        return this != NON_SIGNE && this != A_SIGNER;
    }
}
