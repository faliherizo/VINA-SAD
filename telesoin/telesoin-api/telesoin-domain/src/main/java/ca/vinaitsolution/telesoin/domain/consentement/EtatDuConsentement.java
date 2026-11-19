package ca.vinaitsolution.telesoin.domain.consentement;

/**
 * Position d'un usager sur une finalité, calculée par la dernière déclaration de son historique,
 * jamais saisie.
 */
public enum EtatDuConsentement {
    /** Rien n'est consigné : la règle de la finalité décide (consentement exigé ou non). */
    NON_DECLARE,
    ACCORDE,
    /** L'usager s'est opposé, sans avoir accordé auparavant. */
    REFUSE,
    /** L'usager a retiré un consentement qu'il avait accordé. */
    REVOQUE
}
