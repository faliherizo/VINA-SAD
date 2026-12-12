package ca.vinaitsolution.telesoin.domain.servicerendu;

/**
 * Clés des référentiels que déclare le module des services rendus (ADR-0004, ADR-0043).
 *
 * <p>Statuts, motifs et tâches sont des <strong>listes</strong> de l'établissement. Le code ne lit d'un
 * statut que sa nature ({@link #ATTRIBUT_NATURE}) et d'un motif que l'exigence d'une précision
 * ({@link #ATTRIBUT_PRECISION_EXIGEE}); une tâche n'est comparée qu'à elle-même.
 */
public final class ReferentielsDesServicesRendus {

    /** Statuts de réalisation : chaque valeur déclare l'une des sept natures du critère 7.2. */
    public static final String STATUT = "statut-de-realisation";

    /** Motifs qui justifient un service qui n'a pas été entièrement réalisé (critère 7.3). */
    public static final String MOTIF = "motif-de-non-realisation";

    /** Tâches réalisées au cours d'un service (critère 7.1). */
    public static final String TACHE = "tache-realisee";

    /**
     * Modes de réalisation d'un service rendu (addenda 3, Q19; critères 2.6 et 11.x; ADR-0233) : en présence à
     * domicile, par téléphone, en visioconférence… Le code n'en lit aucun code de valeur : le code externe de la
     * valeur — à défaut son code — est le code du cadre normatif I-CLSC transmis avec la statistique.
     */
    public static final String MODE_DE_REALISATION = "mode-de-realisation";

    /** Attribut du statut : sa {@link NatureDeRealisation}. */
    public static final String ATTRIBUT_NATURE = "nature";

    /** Attribut booléen du motif : vrai si le motif seul ne suffit pas et qu'il faut l'expliquer. */
    public static final String ATTRIBUT_PRECISION_EXIGEE = "precisionExigee";

    private ReferentielsDesServicesRendus() {
    }
}
