package ca.vinaitsolution.telesoin.domain.donnees;

/** Où en est une demande de transmission par rapport au délai fixé par l'organisme. */
public enum SituationDeLaDemande {
    EN_COURS,
    ECHEANCE_DEPASSEE,
    REMISE_DANS_LE_DELAI,
    REMISE_EN_RETARD
}
