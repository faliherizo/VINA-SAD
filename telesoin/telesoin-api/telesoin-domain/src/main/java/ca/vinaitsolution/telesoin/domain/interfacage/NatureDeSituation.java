package ca.vinaitsolution.telesoin.domain.interfacage;

/**
 * Les changements de situation qu'un système source autorisé peut signaler (critère 5.4, ADR-0063) : chacun peut
 * avoir une incidence sur les services à domicile, et c'est à l'équipe de juger laquelle.
 */
public enum NatureDeSituation {
    HOSPITALISATION("Hospitalisation", true),
    HEBERGEMENT("Admission en hébergement", true),
    DECES("Décès", true),
    RETOUR_A_DOMICILE("Retour à domicile", false);

    private final String enClair;
    private final boolean proposeUneSuspension;

    NatureDeSituation(String enClair, boolean proposeUneSuspension) {
        this.enClair = enClair;
        this.proposeUneSuspension = proposeUneSuspension;
    }

    public String enClair() {
        return enClair;
    }

    /** Une hospitalisation, un hébergement ou un décès proposent de suspendre; un retour, de reprendre. */
    public boolean proposeUneSuspension() {
        return proposeUneSuspension;
    }
}
