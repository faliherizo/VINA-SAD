package ca.vinaitsolution.telesoin.domain.partenaire;

/**
 * De quel côté vient un message échangé sur un mandat (critère 8.4, ADR-0047) : l'établissement ou le
 * partenaire. Le code lit la valeur pour dire à chacun ce qui lui est adressé; ce n'est pas une liste de
 * l'établissement.
 */
public enum CoteDeLEchange {
    ETABLISSEMENT,
    PARTENAIRE
}
