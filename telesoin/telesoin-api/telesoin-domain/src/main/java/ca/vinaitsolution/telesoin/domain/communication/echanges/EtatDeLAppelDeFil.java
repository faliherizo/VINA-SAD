package ca.vinaitsolution.telesoin.domain.communication.echanges;

/**
 * Où en est un appel lancé depuis un fil (ADR-0182). « Manqué » n'est pas « terminé » : personne n'a rejoint
 * l'appelant, l'appel n'a pas eu lieu.
 */
public enum EtatDeLAppelDeFil {
    /** L'appelant attend : personne ne l'a encore rejoint. */
    SONNE,
    /** Une deuxième personne est entrée : on se parle. */
    EN_COURS,
    /** Le dernier présent est parti après qu'on s'est parlé. */
    TERMINE,
    /** Personne n'a rejoint : la sonnerie a expiré, ou l'appelant est reparti seul. */
    MANQUE;

    public boolean estTerminal() {
        return this == TERMINE || this == MANQUE;
    }
}
