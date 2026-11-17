package ca.vinaitsolution.telesoin.domain.partage;

/**
 * Manière dont une donnée — mesure ou réponse à un questionnaire — est parvenue à la plateforme.
 *
 * <p>Noyau partagé : la télésurveillance et les questionnaires l'emploient tous deux, et aucun des
 * deux modules ne doit dépendre de l'autre pour le nommer (US-103).
 *
 * <p>Porté par chaque mesure, ce mode est une donnée d'évaluation de premier plan : il distingue une
 * mesure instrumentale d'une valeur autodéclarée, et documente les barrières de connectivité du
 * territoire (question 12 de l'avis). Les quatre derniers modes sont les voies de rechange offertes
 * lorsque l'usager ne dispose ni d'appareil mobile ni de connexion — exigence structurante de la
 * section 10.4, sans laquelle l'Abitibi-Témiscamingue est hors de portée.
 */
public enum ModeCollecte {
    AUTOMATIQUE("Transmission automatique de l'appareil", true),
    SAISIE_USAGER("Saisie par l'usager", false),
    SAISIE_PROCHE("Saisie par un proche aidant", false),
    SAISIE_MILIEU_VIE("Saisie par le personnel d'une RI ou d'une RPA", false),
    SAISIE_INTERVENANT("Saisie par un intervenant", false),
    RELAIS_TELEPHONIQUE("Collecte par appel téléphonique", false),
    CARNET("Report d'un carnet papier", false);

    private final String libelle;
    private final boolean instrumentale;

    ModeCollecte(String libelle, boolean instrumentale) {
        this.libelle = libelle;
        this.instrumentale = instrumentale;
    }

    public String libelle() {
        return libelle;
    }

    /** Une mesure instrumentale provient directement de l'appareil, sans transcription humaine. */
    public boolean estInstrumentale() {
        return instrumentale;
    }
}
