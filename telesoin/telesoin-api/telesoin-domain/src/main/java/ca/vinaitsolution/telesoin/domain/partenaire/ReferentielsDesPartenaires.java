package ca.vinaitsolution.telesoin.domain.partenaire;

/**
 * Clés des référentiels du module des partenaires (ADR-0004, ADR-0047). Le type d'un partenaire et la
 * nature d'un signalement sont des listes de l'établissement; le code ne lit jamais le code d'une valeur,
 * seulement les attributs du type, qui portent les règles propres à chaque type (critère 8.3).
 */
public final class ReferentielsDesPartenaires {

    /** Types de prestataires du continuum : EÉSAD, RPA, RI, RTF, organismes, autres fournisseurs autorisés. */
    public static final String TYPE = "type-de-partenaire";

    /** Natures d'un signalement du partenaire : écart de service, événement à suivre. */
    public static final String NATURE_DE_SIGNALEMENT = "nature-de-signalement-partenaire";

    /** Attribut booléen du type : ses partenaires ouvrent le portail et reçoivent des orientations. */
    public static final String ACCES_AU_PORTAIL = "accesAuPortail";

    /** Attribut booléen du type : ses partenaires confirment les services qu'ils rendent sous mandat. */
    public static final String CONFIRME_LES_SERVICES = "confirmeLesServices";

    private ReferentielsDesPartenaires() {
    }
}
