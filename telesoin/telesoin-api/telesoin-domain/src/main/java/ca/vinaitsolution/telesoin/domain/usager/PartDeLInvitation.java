package ca.vinaitsolution.telesoin.domain.usager;

/**
 * Ce qu'un message d'invitation porte (US-644, ADR-0244) : le lien d'activation, ou le code de remise; jamais les deux.
 * Le lien d'une invitation venue de la demande de l'usager (US-650) voyage seul : aucun code ne lui est remis,
 * l'activation impose le second facteur à la place.
 */
public enum PartDeLInvitation {
    LIEN,
    CODE,
    LIEN_SANS_CODE;

    /** Vrai si le message porte un lien d'activation, avec ou sans code remis ailleurs. */
    public boolean estUnLien() {
        return this != CODE;
    }
}
