package ca.vinaitsolution.telesoin.domain.planification;

/**
 * Les contrôles faits à l'assignation d'un intervenant (critère 5.3, ADR-0040). Énumération technique :
 * chaque nature est un calcul du domaine, non une valeur que l'établissement inventerait. Ce qu'il
 * configure, c'est la <strong>gravité</strong> de chacune, par le paramètre de module nommé ici.
 *
 * <p>Chaque nature porte sa vérification et son libellé : un contrôle de plus s'ajoute <em>en fin</em>
 * d'énumération avec la sienne (ADR-0055), sans modifier le contrôle qui les enchaîne ni l'agenda qui les dit.
 */
public enum NatureDeConflit {

    /** L'intervenant participe déjà à une autre occurrence qui chevauche celle-ci. */
    CHEVAUCHEMENT("conflitChevauchement", GraviteDeConflit.AVERTISSEMENT,
            "Chevauchement avec une autre intervention", new VerificationDuChevauchement()),
    /** L'occurrence sort de son temps disponible : hors de ses quarts, pendant une pause ou une absence. */
    INDISPONIBILITE("conflitIndisponibilite", GraviteDeConflit.AVERTISSEMENT,
            "Hors de sa disponibilité (horaire, pause ou absence)", new VerificationDeLaDisponibilite()),
    /** Il lui manque une compétence ou une qualification que l'intervention requiert. */
    COMPETENCE_MANQUANTE("conflitCompetence", GraviteDeConflit.BLOCAGE,
            "Compétence ou qualification manquante", new VerificationDesCompetences()),
    /**
     * Ses rôles connus ne lui donnent pas la permission de réaliser une intervention planifiée. Averti par
     * défaut : les rôles d'un compte fédéré n'arrivent qu'avec son jeton, et restent inconnus ici.
     */
    PERMISSION_MANQUANTE("conflitPermission", GraviteDeConflit.AVERTISSEMENT,
            "Permission de réaliser une intervention planifiée manquante", new VerificationDeLaPermission()),
    /**
     * Une consigne de sécurité en vigueur de l'usager exige deux intervenants, et l'occurrence n'en aurait qu'un
     * (critère 3.5, ADR-0055). Bloquée par défaut : c'est une consigne de sécurité, et l'établissement peut
     * choisir de seulement avertir.
     */
    DEUX_INTERVENANTS_REQUIS("conflitDeuxIntervenants", GraviteDeConflit.BLOCAGE,
            "Une consigne de sécurité exige deux intervenants", new VerificationDeLEffectif()),
    /**
     * Une compétence requise lui est reconnue, mais échue au jour de l'occurrence (US-582, ADR-0185). Averti par
     * défaut — signaler; l'établissement peut bloquer, et seule une dérogation motivée la lève alors (US-585).
     */
    COMPETENCE_ECHUE("conflitCompetenceEchue", GraviteDeConflit.AVERTISSEMENT,
            "Compétence échue au jour de l'intervention", new VerificationDesCompetencesEchues()),
    /**
     * L'occurrence lui ferait franchir une règle de travail du lieu — repos minimal, heures par jour ou par semaine
     * (US-583, ADR-0185). Avertie par défaut : un écart est signalé, jamais imposé en silence; l'établissement peut
     * bloquer, et seule une dérogation motivée le lève alors (US-585).
     */
    REGLE_DE_TRAVAIL("conflitRegleDeTravail", GraviteDeConflit.AVERTISSEMENT,
            "Règle de travail franchie", new VerificationDesReglesDeTravail());

    private final String parametre;
    private final GraviteDeConflit parDefaut;
    private final String libelle;
    private final VerificationDeConflit verification;

    NatureDeConflit(String parametre, GraviteDeConflit parDefaut, String libelle, VerificationDeConflit verification) {
        this.parametre = parametre;
        this.parDefaut = parDefaut;
        this.libelle = libelle;
        this.verification = verification;
    }

    /** Clé du paramètre de module qui fixe la gravité de ce conflit dans l'établissement. */
    public String parametre() {
        return parametre;
    }

    /** La gravité tant que l'établissement n'en a pas fixé d'autre : la lecture prudente du Devis. */
    public GraviteDeConflit parDefaut() {
        return parDefaut;
    }

    /** Ce que le conflit veut dire, en toutes lettres, pour l'agenda et la continuité. */
    public String libelle() {
        return libelle;
    }

    /** Ce que cette nature vérifie à l'assignation. */
    public VerificationDeConflit verification() {
        return verification;
    }
}
