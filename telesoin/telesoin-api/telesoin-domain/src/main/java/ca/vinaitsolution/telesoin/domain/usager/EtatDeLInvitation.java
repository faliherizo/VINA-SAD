package ca.vinaitsolution.telesoin.domain.usager;

/** Où en est une invitation au portail à un instant donné (US-642, ADR-0244); seule une invitation active s'active. */
public enum EtatDeLInvitation {
    ACTIVE,
    ECHUE,
    REVOQUEE,
    CONSOMMEE
}
