package ca.vinaitsolution.telesoin.domain.horaire;

/**
 * Clés des référentiels que déclare le module des horaires (ADR-0004, ADR-0033).
 *
 * <p>Le type d'absence est une <strong>liste</strong> de l'établissement : il en ajoute, en renomme, en
 * désactive sans livraison. Le code n'en lit aucun code particulier : toute absence active retire son
 * temps de la disponibilité, quel que soit son type.
 */
public final class ReferentielsDesHoraires {

    /** Types d'absence d'un intervenant. */
    public static final String TYPE_D_ABSENCE = "type-d-absence";

    private ReferentielsDesHoraires() {
    }
}
