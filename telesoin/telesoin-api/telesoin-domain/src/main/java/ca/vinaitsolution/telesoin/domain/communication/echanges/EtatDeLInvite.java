package ca.vinaitsolution.telesoin.domain.communication.echanges;

/** Où en est chaque personne invitée à un appel de fil (ADR-0182). */
public enum EtatDeLInvite {
    /** L'appel lui sonne; elle n'a pas encore répondu. */
    INVITE,
    /** Elle est dans l'appel. */
    PRESENT,
    /** Elle y est entrée, puis en est sortie. */
    PARTI,
    /** Elle a laissé sonner sans entrer. */
    IGNORE
}
