package ca.vinaitsolution.telesoin.domain.servicerendu;

/**
 * Les mécanismes de confirmation d'un service (critère 7.6, ADR-0043). Énumération technique : chacun est
 * une stratégie codée — qui peut l'employer, sur quelle occurrence, avec quelle preuve. L'établissement
 * choisit lesquels il offre (paramètre du module) et à quels profils, par les permissions de leurs rôles.
 *
 * <p>Six mécanismes sont livrés : l'intervenant, la saisie administrative, le partenaire sous mandat (critère 8.5,
 * ADR-0047) et, depuis l'ADR-0103, les trois candidats de la question 7.6 du Devis — la signature de l'usager, la
 * géolocalisation de l'intervenant et l'appel de confirmation. Ces trois derniers produisent chacun une preuve
 * ({@link PreuveDeConfirmation}) et ne sont pas offerts tant que l'établissement ne les active pas : la réponse de
 * l'organisme à la question 7.6 devient un choix de configuration.
 */
public enum ModeDeConfirmation {

    /** L'intervenant qui a rendu le service le confirme lui-même, sur une occurrence où il est assigné. */
    PAR_L_INTERVENANT("confirmationParLIntervenant", false, true),
    /**
     * Une personne de l'administration le saisit a posteriori, d'après une pièce qu'elle cite (feuille de
     * route, appel de l'intervenant) : la provenance est obligatoire.
     */
    SAISIE_ADMINISTRATIVE("saisieAdministrative", true, true),
    /**
     * Le partenaire confirme le service qu'il a rendu sous un mandat en cours (critère 8.5, ADR-0047), depuis
     * son portail : sur une occurrence issue de la demande qui lui est confiée, et si son type le permet.
     */
    PAR_LE_PARTENAIRE("confirmationParLePartenaire", false, true),
    /**
     * L'intervenant assigné fait signer l'usager, ou son représentant, sur son appareil (ADR-0103) : tracé manuscrit,
     * ou nom tapé pour qui ne peut tracer; le récapitulatif signé est scellé par le fournisseur de signature.
     */
    SIGNATURE_DE_L_USAGER("signatureDeLUsager", false, false),
    /**
     * L'intervenant assigné confirme sur place (ADR-0103) : sa position, relevée à la confirmation, est comparée au
     * lieu de la prestation; seul le constat (dans la zone, hors zone, indisponible) et la distance arrondie restent.
     */
    GEOLOCALISATION("geolocalisationDeLIntervenant", false, false),
    /**
     * Une personne de l'équipe appelle l'usager et consigne l'appel (ADR-0103) : quand, joint ou non, avec qui, et ce
     * qu'il en ressort. Aucune téléphonie n'est intégrée : l'appel est consigné.
     */
    APPEL_DE_CONFIRMATION("appelDeConfirmation", false, false);

    private final String parametre;
    private final boolean exigeUneProvenance;
    private final boolean offertParDefaut;

    ModeDeConfirmation(String parametre, boolean exigeUneProvenance, boolean offertParDefaut) {
        this.parametre = parametre;
        this.exigeUneProvenance = exigeUneProvenance;
        this.offertParDefaut = offertParDefaut;
    }

    /** Clé du paramètre booléen de module qui offre ce mécanisme dans l'établissement. */
    public String parametre() {
        return parametre;
    }

    public boolean exigeUneProvenance() {
        return exigeUneProvenance;
    }

    /** Vrai si l'établissement l'offre tant qu'il n'en a pas décidé : les mécanismes déjà en service avant l'ADR-0103. */
    public boolean offertParDefaut() {
        return offertParDefaut;
    }

    /** Vrai si la confirmation par ce mécanisme porte une preuve de sa nature ({@link PreuveDeConfirmation#mode()}). */
    public boolean exigeUnePreuve() {
        return this == SIGNATURE_DE_L_USAGER || this == GEOLOCALISATION || this == APPEL_DE_CONFIRMATION;
    }
}
