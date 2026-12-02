package ca.vinaitsolution.telesoin.domain.planification;

/**
 * Où en est une compétence par rapport à sa date de validité, au jour du relevé (US-582, ADR-0185). Énumération
 * technique : le relevé et l'écran en dépendent.
 */
public enum EtatDEcheance {

    /** Sa date de validité est passée : elle ne qualifie plus. */
    ECHUE,
    /** Elle échoit dans l'horizon du relevé, aujourd'hui compris. */
    A_ECHOIR
}
