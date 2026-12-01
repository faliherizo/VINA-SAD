package ca.vinaitsolution.telesoin.domain.partenaire;

/** Où en est un accès en lecture seule à un plan, à une date (ADR-0178) : le calcul le donne, rien ne l'écrit. */
public enum EtatDeLAccesAuPlan {

    /** Accordé, non retiré, et la date de fin n'est pas passée. */
    EN_VIGUEUR,

    /** La date de fin est passée : le partenaire ne lit plus le plan. */
    ECHU,

    /** Retiré par l'établissement, ou avec la nomination. */
    RETIRE
}
