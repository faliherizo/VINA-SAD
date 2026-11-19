package ca.vinaitsolution.telesoin.domain.soutien;

/** Situation d'un accès de soutien à un instant, calculée de ses décisions et de l'horloge, jamais saisie. */
public enum SituationDeLAcces {

    EN_ATTENTE("En attente"),
    EN_COURS("En cours"),
    REFUSE("Refusé"),
    REVOQUE("Révoqué"),
    EXPIRE("Expiré");

    private final String enClair;

    SituationDeLAcces(String enClair) {
        this.enClair = enClair;
    }

    public String enClair() {
        return enClair;
    }
}
