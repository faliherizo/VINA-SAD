package ca.vinaitsolution.telesoin.domain.interfacage;

/**
 * Ce qu'il est advenu d'un message d'interface, à chaque traitement (critère 19.4, ADR-0063). Un doublon n'est pas un
 * état du message mais une réception de plus, consignée sans rien retraiter.
 */
public enum StatutDeMessage {
    TRAITE("Traité"),
    /** Message sortant constitué, pas encore remis à son destinataire. */
    EN_ATTENTE("En attente de remise"),
    EN_ERREUR("En erreur — à reprendre"),
    REJETE("Rejeté"),
    DOUBLON("Doublon reçu — non retraité");

    private final String enClair;

    StatutDeMessage(String enClair) {
        this.enClair = enClair;
    }

    public String enClair() {
        return enClair;
    }
}
