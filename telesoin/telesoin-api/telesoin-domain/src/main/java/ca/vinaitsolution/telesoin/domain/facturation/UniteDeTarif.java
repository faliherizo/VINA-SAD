package ca.vinaitsolution.telesoin.domain.facturation;

/** L'unité d'un tarif d'entente (critère 9.1, ADR-0067) : l'heure de service, ou la visite. */
public enum UniteDeTarif {
    HEURE("heure"),
    VISITE("visite");

    private final String enClair;

    UniteDeTarif(String enClair) {
        this.enClair = enClair;
    }

    public String enClair() {
        return enClair;
    }
}
