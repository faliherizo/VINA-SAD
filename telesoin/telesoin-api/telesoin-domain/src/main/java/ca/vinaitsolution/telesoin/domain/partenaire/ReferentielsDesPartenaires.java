package ca.vinaitsolution.telesoin.domain.partenaire;

import static ca.vinaitsolution.telesoin.domain.referentiel.SemenceDeValeur.de;

import ca.vinaitsolution.telesoin.domain.referentiel.TypeDeReferentiel;

/**
 * Clés des référentiels du module des partenaires (ADR-0004, ADR-0047). Le type d'un partenaire et la
 * nature d'un signalement sont des listes de l'établissement; le code ne lit jamais le code d'une valeur.
 * Les règles propres à chaque type (critère 8.3) ne sont plus des attributs du référentiel : ce sont les
 * {@link ReglesDuTypeDePartenaire}, versionnées à part (ADR-0141).
 */
public final class ReferentielsDesPartenaires {

    /** Types de prestataires du continuum : EÉSAD, RPA, RI, RTF, ASSS, AAD, autres fournisseurs autorisés. */
    public static final String TYPE = "type-de-partenaire";

    /** Natures d'un signalement du partenaire : écart de service, événement à suivre. */
    public static final String NATURE_DE_SIGNALEMENT = "nature-de-signalement-partenaire";

    /**
     * Types de partenaires et de prestataires du continuum SAD (critère 8.3 du Devis, ADR-0047), tels que le Devis
     * les nomme. Leurs règles et accès ne sont pas des attributs de la valeur : ce sont les règles par type, versionnées
     * et administrées à part (ADR-0141), fermées tant que l'établissement ne les a pas écrites.
     */
    public static TypeDeReferentiel typeDePartenaire() {
        return TypeDeReferentiel.declarer(TYPE, "partenaires")
                .valeurs(de("EESAD", "Entreprise d'économie sociale en aide à domicile (EÉSAD)")
                                .enAnglais("Social economy home care enterprise"),
                        de("RPA", "Résidence privée pour aînés (RPA)").enAnglais("Private seniors' residence"),
                        de("RI", "Ressource intermédiaire (RI)").enAnglais("Intermediate resource"),
                        de("RTF", "Ressource de type familial (RTF)").enAnglais("Family-type resource"),
                        // Addenda 1, Q12 et Q37 (US-564) : l'aide dispensée à l'interne et l'allocation directe.
                        de("ASSS", "Aide dispensée à l'interne (ASSS de l'établissement)")
                                .enAnglais("In-house help (the institution's health and social services auxiliaries)"),
                        de("AAD", "Allocation directe en aide à domicile (AAD, anciennement chèque emploi-service)")
                                .enAnglais("Direct home-help allowance (formerly service employment paycheque)"),
                        de("AUTRE_FOURNISSEUR", "Autre fournisseur autorisé").enAnglais("Other authorized provider"));
    }

    private ReferentielsDesPartenaires() {
    }
}
