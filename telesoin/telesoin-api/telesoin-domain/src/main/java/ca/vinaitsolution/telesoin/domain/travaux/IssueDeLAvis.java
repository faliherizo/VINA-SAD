package ca.vinaitsolution.telesoin.domain.travaux;

/**
 * ADR-0187 — ce qu'il est advenu d'un avis : remis au relais de courriel, refusé par lui, non tenté faute de relais
 * configuré, ou sans destinataire parce que l'établissement n'a déclaré aucun contact. Un avis non tenté se consigne
 * tout de même : l'exploitation doit savoir qu'elle a encore à prévenir l'établissement par un autre moyen.
 */
public enum IssueDeLAvis {
    REMIS,
    NON_REMIS,
    SANS_RELAIS,
    SANS_CONTACT
}
