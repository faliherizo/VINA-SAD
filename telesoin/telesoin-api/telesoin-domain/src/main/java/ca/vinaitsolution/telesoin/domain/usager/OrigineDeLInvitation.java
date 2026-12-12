package ca.vinaitsolution.telesoin.domain.usager;

/**
 * D'où vient une invitation au portail (US-643, ADR-0244, décision du 2026-12-12) : d'un geste du personnel, qui a
 * remis le code en personne, au téléphone ou par lettre; ou de la demande d'accès que l'usager a faite lui-même
 * (US-650), où le lien part au courriel de la fiche sans remise en personne.
 */
public enum OrigineDeLInvitation {

    /** Émise par le personnel, code de remise donné par un autre canal que le lien. */
    PERSONNEL(false),

    /**
     * Venue d'une demande d'accès de l'usager : faute de code remis en personne, l'activation impose l'enrôlement du
     * second facteur.
     */
    DEMANDE_DE_L_USAGER(true);

    private final boolean imposeLeSecondFacteur;

    OrigineDeLInvitation(boolean imposeLeSecondFacteur) {
        this.imposeLeSecondFacteur = imposeLeSecondFacteur;
    }

    /** Vrai si cette origine impose le second facteur au compte ouvert, quel que soit le paramètre de l'établissement. */
    public boolean imposeLeSecondFacteur() {
        return imposeLeSecondFacteur;
    }
}
