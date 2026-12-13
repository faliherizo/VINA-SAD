package ca.vinaitsolution.telesoin.domain.usager;

/**
 * Ce qu'un message au titulaire d'un compte du portail porte (US-644, ADR-0244) : le lien d'activation, ou le code de
 * remise, jamais les deux; ou l'avis qu'une fusion de dossiers a suspendu son compte (US-647), qui ne porte que
 * l'adresse de connexion du portail.
 */
public enum PartDeLInvitation {
    LIEN,
    CODE,
    AVIS_DE_FUSION
}
