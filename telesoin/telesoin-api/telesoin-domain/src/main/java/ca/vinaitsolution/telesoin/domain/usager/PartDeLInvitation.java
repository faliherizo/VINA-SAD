package ca.vinaitsolution.telesoin.domain.usager;

/** Ce qu'un message d'invitation porte (US-644, ADR-0244) : le lien d'activation, ou le code de remise; jamais les deux. */
public enum PartDeLInvitation {
    LIEN,
    CODE
}
