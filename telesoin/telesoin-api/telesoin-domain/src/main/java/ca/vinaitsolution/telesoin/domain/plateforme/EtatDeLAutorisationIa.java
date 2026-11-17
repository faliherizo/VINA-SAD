package ca.vinaitsolution.telesoin.domain.plateforme;

/** État d'une autorisation un jour donné. */
public enum EtatDeLAutorisationIa {
    /** Sa période de validité n'a pas commencé. */
    A_VENIR,
    EN_VIGUEUR,
    /** Sa période de validité est passée. */
    EXPIREE,
    /** L'organisme l'a retirée, et le retrait a pris effet. */
    RETIREE
}
