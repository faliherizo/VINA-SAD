package ca.vinaitsolution.telesoin.domain.soutien;

/**
 * Nature d'une décision de l'établissement sur un accès de soutien. L'ordre est imposé par
 * {@link AccesDeSoutien} : approbation ou refus d'abord, révocation ensuite, d'un accès approuvé.
 */
public enum NatureDeLaDecision {
    APPROBATION,
    REFUS,
    REVOCATION
}
