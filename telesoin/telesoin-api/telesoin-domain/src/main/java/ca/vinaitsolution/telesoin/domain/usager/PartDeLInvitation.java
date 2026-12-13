package ca.vinaitsolution.telesoin.domain.usager;

/**
 * Ce qu'un message au titulaire d'un compte du portail porte (US-644, ADR-0244) : le lien d'activation, ou le code de
 * remise, jamais les deux. Le lien d'une invitation venue de la demande de l'usager (US-650) voyage seul : aucun code ne
 * lui est remis, l'activation impose le second facteur à la place. L'avis qu'une fusion de dossiers a suspendu un compte
 * (US-647) ne porte que l'adresse de connexion du portail.
 */
public enum PartDeLInvitation {
    LIEN,
    CODE,
    LIEN_SANS_CODE,
    AVIS_DE_FUSION;

    /**
     * Vrai si le message porte un lien d'activation, avec ou sans code remis ailleurs. Énuméré plutôt que déduit par
     * exclusion : l'avis de fusion n'est pas un lien d'activation, et une part ajoutée demain ne doit pas le devenir
     * par défaut.
     */
    public boolean estUnLien() {
        return this == LIEN || this == LIEN_SANS_CODE;
    }
}
