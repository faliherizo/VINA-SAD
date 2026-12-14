package ca.vinaitsolution.telesoin.domain.usager;

/** Où en est une représentation, à un jour donné de l'établissement (US-646). */
public enum EtatDeLaRepresentation {

    /** Désignée par invitation : le compte du représentant ne s'est pas encore ouvert. */
    EN_ATTENTE_DE_L_ACTIVATION,

    /** Le représentant agit; l'échéance de revue est loin. */
    EN_VIGUEUR,

    /** L'échéance de revue approche : elle tombe dans le préavis de l'établissement. */
    A_REVISER,

    /** L'échéance de revue est passée sans revue. */
    REVUE_ECHUE,

    /** La représentation a pris fin. */
    TERMINEE
}
