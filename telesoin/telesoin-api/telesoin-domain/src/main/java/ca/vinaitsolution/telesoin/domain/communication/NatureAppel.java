package ca.vinaitsolution.telesoin.domain.communication;

/**
 * Nature d'un appel, qui décide de qui peut l'ouvrir et de ce qu'il transporte.
 *
 * <p>La distinction n'est pas cosmétique : un appel de télésurveillance programmé et un appel
 * déclenché par une alerte critique n'appellent ni la même urgence de réponse, ni la même trace au
 * dossier. Les compter ensemble rendrait l'un et l'autre illisibles à l'évaluation.
 */
public enum NatureAppel {

    /** Appel de suivi programmé, à l'initiative de l'équipe. */
    SUIVI_PROGRAMME("Suivi programmé", true),

    /** Appel déclenché par une alerte : l'équipe rappelle l'usager. */
    REPONSE_A_UNE_ALERTE("Réponse à une alerte", true),

    /**
     * Appel demandé par l'usager ou un proche.
     *
     * <p>Le seul que l'usager puisse ouvrir. Lui interdire d'appeler ferait de la plateforme un
     * canal à sens unique, ce qui contredit l'esprit de la section 10.4.
     */
    DEMANDE_DE_LUSAGER("Demande de l'usager", false),

    /** Appel d'enseignement ou d'accompagnement technique, souvent avec un proche aidant. */
    ACCOMPAGNEMENT("Accompagnement ou enseignement", true);

    private final String libelle;
    private final boolean reserveALEquipe;

    NatureAppel(String libelle, boolean reserveALEquipe) {
        this.libelle = libelle;
        this.reserveALEquipe = reserveALEquipe;
    }

    public String libelle() {
        return libelle;
    }

    /** Seule l'équipe clinique peut ouvrir un appel de cette nature. */
    public boolean estReserveALEquipe() {
        return reserveALEquipe;
    }
}
