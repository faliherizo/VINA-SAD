package ca.vinaitsolution.telesoin.domain.planification;

/**
 * Les contrôles faits à l'assignation d'un intervenant (critère 5.3, ADR-0040). Énumération technique :
 * chaque nature est un calcul du domaine, non une valeur que l'établissement inventerait. Ce qu'il
 * configure, c'est la <strong>gravité</strong> de chacune, par le paramètre de module nommé ici.
 */
public enum NatureDeConflit {

    /** L'intervenant participe déjà à une autre occurrence qui chevauche celle-ci. */
    CHEVAUCHEMENT("conflitChevauchement", GraviteDeConflit.AVERTISSEMENT),
    /** L'occurrence sort de son temps disponible : hors de ses quarts, pendant une pause ou une absence. */
    INDISPONIBILITE("conflitIndisponibilite", GraviteDeConflit.AVERTISSEMENT),
    /** Il lui manque une compétence ou une qualification que l'intervention requiert. */
    COMPETENCE_MANQUANTE("conflitCompetence", GraviteDeConflit.BLOCAGE),
    /**
     * Ses rôles connus ne lui donnent pas la permission de réaliser une intervention planifiée. Averti par
     * défaut : les rôles d'un compte fédéré n'arrivent qu'avec son jeton, et restent inconnus ici.
     */
    PERMISSION_MANQUANTE("conflitPermission", GraviteDeConflit.AVERTISSEMENT);

    private final String parametre;
    private final GraviteDeConflit parDefaut;

    NatureDeConflit(String parametre, GraviteDeConflit parDefaut) {
        this.parametre = parametre;
        this.parDefaut = parDefaut;
    }

    /** Clé du paramètre de module qui fixe la gravité de ce conflit dans l'établissement. */
    public String parametre() {
        return parametre;
    }

    /** La gravité tant que l'établissement n'en a pas fixé d'autre : la lecture prudente du Devis. */
    public GraviteDeConflit parDefaut() {
        return parDefaut;
    }
}
