package ca.vinaitsolution.telesoin.domain.donnees;

/** Où en est une instruction de destruction par rapport à son échéance; calculée, jamais saisie. */
public enum SituationDeLInstruction {
    A_EXECUTER,
    ECHEANCE_DEPASSEE,
    EXECUTEE_DANS_LE_DELAI,
    EXECUTEE_HORS_DELAI
}
