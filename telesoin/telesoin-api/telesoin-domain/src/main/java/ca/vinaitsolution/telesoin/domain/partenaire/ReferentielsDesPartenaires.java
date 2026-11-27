package ca.vinaitsolution.telesoin.domain.partenaire;

/**
 * Clés des référentiels du module des partenaires (ADR-0004, ADR-0047). Le type d'un partenaire et la
 * nature d'un signalement sont des listes de l'établissement; le code ne lit jamais le code d'une valeur.
 * Les règles propres à chaque type (critère 8.3) ne sont plus des attributs du référentiel : ce sont les
 * {@link ReglesDuTypeDePartenaire}, versionnées à part (ADR-0141).
 */
public final class ReferentielsDesPartenaires {

    /** Types de prestataires du continuum : EÉSAD, RPA, RI, RTF, autres fournisseurs autorisés. */
    public static final String TYPE = "type-de-partenaire";

    /** Natures d'un signalement du partenaire : écart de service, événement à suivre. */
    public static final String NATURE_DE_SIGNALEMENT = "nature-de-signalement-partenaire";

    private ReferentielsDesPartenaires() {
    }
}
