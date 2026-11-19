package ca.vinaitsolution.telesoin.domain.demande;

/**
 * Où en est une orientation (critère 2.4) : proposée, puis une seule réponse. Le code en lit chaque
 * valeur — l'acceptation confie la demande au destinataire, les autres la laissent à l'émetteur —, et
 * aucune autre réponse n'aurait de suite : ce n'est pas une liste de l'établissement (ADR-0029).
 */
public enum StatutDOrientation {
    PROPOSEE("Proposée"),
    ACCEPTEE("Acceptée"),
    REFUSEE("Refusée"),
    RETIREE("Retirée");

    private final String libelle;

    StatutDOrientation(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }
}
