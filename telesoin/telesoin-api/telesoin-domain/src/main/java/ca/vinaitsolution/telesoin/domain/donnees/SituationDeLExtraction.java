package ca.vinaitsolution.telesoin.domain.donnees;

/** Où en est l'extraction de fin de contrat par rapport au délai de 30 jours (Contrat 10.06). */
public enum SituationDeLExtraction {
    EN_COURS,
    ECHEANCE_DEPASSEE,
    REMISE_DANS_LE_DELAI,
    REMISE_EN_RETARD
}
