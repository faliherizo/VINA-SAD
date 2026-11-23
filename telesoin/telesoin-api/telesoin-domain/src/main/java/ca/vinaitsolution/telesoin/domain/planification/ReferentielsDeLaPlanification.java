package ca.vinaitsolution.telesoin.domain.planification;

/**
 * Clés des référentiels que déclare le module de planification (ADR-0004, ADR-0040).
 *
 * <p>Mode, priorité et compétence sont des <strong>listes</strong> de l'établissement : il en ajoute, en
 * renomme, en désactive sans livraison. Le code n'en lit aucun code de valeur : le mode se montre à
 * l'agenda et compte en heures directes s'il est direct, la priorité ordonne par son rang, et une compétence n'est comparée qu'à elle-même.
 */
public final class ReferentielsDeLaPlanification {

    /** Modes d'intervention : visite à domicile, appel, téléconsultation, rencontre, coordination… */
    public static final String MODE = "mode-d-intervention";

    /** Priorités d'une intervention planifiée, ordonnées par l'attribut {@link #ATTRIBUT_RANG}. */
    public static final String PRIORITE = "priorite-d-intervention";

    /** Compétences et qualifications qu'une intervention requiert, et qu'un intervenant détient. */
    public static final String COMPETENCE = "competence";

    /**
     * Motifs d'un remplacement ou d'un transfert de charge (critères 2.7, 5.5 et 5.12, ADR-0044) : absence,
     * départ, répartition de la charge… Consignés, jamais interprétés.
     */
    public static final String MOTIF_DE_TRANSFERT = "motif-de-transfert";

    /** Motifs d'une suspension des services d'un usager (critère 5.11, ADR-0044) : hospitalisation, absence… */
    public static final String MOTIF_DE_SUSPENSION = "motif-de-suspension";

    /**
     * Motifs d'un écart entre la route planifiée et la route exécutée (critère 6.6, ADR-0070) : circulation, urgence
     * chez un usager, usager absent… Consignés, jamais interprétés.
     */
    public static final String MOTIF_D_ECART_DE_ROUTE = "motif-d-ecart-de-route";

    /**
     * Attribut booléen du mode d'intervention : vrai si l'activité se passe avec l'usager (visite, appel,
     * téléconsultation) — les heures directes de la charge de travail (critère 5.9, ADR-0045).
     */
    public static final String ATTRIBUT_DIRECT = "direct";

    /** Attribut entier de la priorité : 1 passe avant 2 à l'agenda. */
    public static final String ATTRIBUT_RANG = "rang";

    private ReferentielsDeLaPlanification() {
    }
}
