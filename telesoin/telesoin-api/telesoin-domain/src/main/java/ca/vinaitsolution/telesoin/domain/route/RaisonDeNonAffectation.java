package ca.vinaitsolution.telesoin.domain.route;

/** Pourquoi une intervention n'a pu être placée sur aucune route (critère 6.7, ADR-0062). */
public enum RaisonDeNonAffectation {
    AUCUN_INTERVENANT_COMPETENT("Aucun intervenant disponible ne tient les compétences requises."),
    HORS_DES_QUARTS("Sa fenêtre ne recoupe le quart d'aucun intervenant compétent."),
    PLUS_DE_PLACE("Aucune route ne peut l'accueillir dans sa fenêtre : trajets ou durées trop longs."),
    LIEU_INTROUVABLE("L'adresse du lieu n'a pas pu être localisée.");

    private final String enClair;

    RaisonDeNonAffectation(String enClair) {
        this.enClair = enClair;
    }

    public String enClair() {
        return enClair;
    }
}
