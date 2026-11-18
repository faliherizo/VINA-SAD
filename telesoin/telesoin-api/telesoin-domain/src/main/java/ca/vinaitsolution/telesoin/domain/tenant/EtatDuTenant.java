package ca.vinaitsolution.telesoin.domain.tenant;

/**
 * Cycle de vie d'un établissement sur la plateforme (DYN-SA-02).
 *
 * <p>Seul l'état {@link #ACTIF} ouvre des sessions, et en garde : quitter cet état met fin aussi aux
 * sessions déjà ouvertes, à leur requête suivante (ADR-0022, complément). {@link #EN_CLOTURE} est le temps de l'extraction
 * (30 jours, Contrat 10.06) et de la destruction (Contrat 10.23.06); {@link #CLOTURE} est final.
 */
public enum EtatDuTenant {
    EN_PREPARATION,
    ACTIF,
    SUSPENDU,
    EN_CLOTURE,
    CLOTURE
}
