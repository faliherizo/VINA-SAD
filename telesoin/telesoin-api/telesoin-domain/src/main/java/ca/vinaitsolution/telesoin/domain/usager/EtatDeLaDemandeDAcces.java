package ca.vinaitsolution.telesoin.domain.usager;

/** Où en est une demande d'accès au portail (US-650, ADR-0244). L'échéance se lit sur l'instant, non sur l'état. */
public enum EtatDeLaDemandeDAcces {

    /** Dans la file de l'établissement, en attente d'une concordance ou d'une intervenante. */
    EN_ATTENTE,

    /** Accord consigné et invitation partie au courriel de la fiche. */
    ACCEPTEE,

    /** Rejetée par une intervenante, avec son motif. */
    REJETEE
}
