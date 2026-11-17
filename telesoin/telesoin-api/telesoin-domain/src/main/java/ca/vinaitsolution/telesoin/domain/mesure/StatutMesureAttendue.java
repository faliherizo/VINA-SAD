package ca.vinaitsolution.telesoin.domain.mesure;

/**
 * Statut d'une occurrence de mesure planifiée par le protocole.
 *
 * <p>Décision d'architecture AD-04. Cette machine à états est la réponse à la question 5 de l'avis —
 * distinguer une mesure non prise d'une mesure non transmise. Sans occurrence matérialisée
 * <em>avant</em> l'événement, une plateforme ne voit que ce qu'elle reçoit et ne peut pas faire
 * cette distinction.
 */
public enum StatutMesureAttendue {

    /** Occurrence créée par le protocole, échéance non encore dépassée. */
    PLANIFIEE("Planifiée"),

    /** Mesure reçue dans la fenêtre de tolérance. */
    SATISFAITE("Satisfaite"),

    /** Échéance dépassée, aucune donnée reçue : l'usager n'a pas pris sa mesure. */
    NON_PRISE("Non prise"),

    /**
     * Une donnée horodatée dans la fenêtre est parvenue après l'échéance : la mesure avait bien été
     * prise, c'est la transmission qui a fait défaut. Bascule rétroactive depuis {@link #NON_PRISE},
     * elle-même tracée.
     */
    PRISE_NON_TRANSMISE("Prise mais non transmise"),

    /** Occurrence annulée — suspension ou clôture du suivi, ou changement de protocole. */
    ANNULEE("Annulée");

    private final String libelle;

    StatutMesureAttendue(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }

    /** Une occurrence résolue ne bouge plus, sauf la bascule rétroactive prévue ci-dessus. */
    public boolean estResolue() {
        return this == SATISFAITE || this == PRISE_NON_TRANSMISE || this == ANNULEE;
    }

    /** L'occurrence compte-t-elle comme une transmission réussie dans le taux de complétude ? */
    public boolean compteCommeTransmise() {
        return this == SATISFAITE || this == PRISE_NON_TRANSMISE;
    }
}
