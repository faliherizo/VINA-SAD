package ca.vinaitsolution.telesoin.domain.horaire;

/**
 * Clés des référentiels que déclare le module des horaires (ADR-0004, ADR-0033).
 *
 * <p>Le type d'absence est une <strong>liste</strong> de l'établissement : il en ajoute, en renomme, en
 * désactive sans livraison. Le code n'en lit aucun code particulier : toute absence active retire son
 * temps de la disponibilité, quel que soit son type. Il en lit un attribut : le seuil de durée au-delà duquel la
 * continuité propose un transfert temporaire de la charge plutôt qu'une réaffectation occurrence par occurrence
 * (US-584, ADR-0186).
 */
public final class ReferentielsDesHoraires {

    /** Types d'absence d'un intervenant. */
    public static final String TYPE_D_ABSENCE = "type-d-absence";

    /** Nombre de jours d'absence au-delà duquel la continuité propose le transfert temporaire de la charge. */
    public static final String ATTRIBUT_SEUIL_DE_TRANSFERT = "seuilDeTransfertJours";

    /**
     * Seuil d'un type dont la valeur ne porte pas encore l'attribut : une semaine de travail. Au-delà, une
     * réaffectation visite par visite occupe le pilotage chaque jour sans rien garantir des suivis.
     */
    public static final int SEUIL_DE_TRANSFERT_PAR_DEFAUT = 5;

    /** Bornes du seuil : au moins un jour, au plus une année. */
    public static final int SEUIL_DE_TRANSFERT_MINIMAL = 1;
    public static final int SEUIL_DE_TRANSFERT_MAXIMAL = 365;

    private ReferentielsDesHoraires() {
    }
}
