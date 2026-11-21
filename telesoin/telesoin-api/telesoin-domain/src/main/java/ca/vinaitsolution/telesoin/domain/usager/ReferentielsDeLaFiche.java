package ca.vinaitsolution.telesoin.domain.usager;

/**
 * Clés des référentiels de la fiche usager SAD (critères 3.2 et 3.5 du Devis, ADR-0026).
 *
 * <p>Langues, types d'adresse, liens et rôles des personnes-ressources, systèmes sources et
 * catégories de consigne sont des <strong>listes</strong> que l'établissement complète sans livraison :
 * le code n'en lit aucune valeur particulière, il les montre et les compare — et lit, d'une catégorie de
 * consigne, l'attribut {@link #ATTRIBUT_EXIGE_DEUX_INTERVENANTS} (ADR-0055). Seule la notion de
 * <em>lieu de prestation</em> reste une donnée de la fiche, non une valeur de liste : la planification
 * et les routes la liront, et une valeur renommée ou désactivée ne doit pas la faire disparaître.
 */
public final class ReferentielsDeLaFiche {

    /** Langue de communication de l'usager. */
    public static final String LANGUE = "langue";

    /** Nature d'une adresse : domicile, adresse postale, adresse temporaire… */
    public static final String TYPE_D_ADRESSE = "type-d-adresse";

    /** Lien d'une personne-ressource avec l'usager : conjoint, enfant, voisin… */
    public static final String LIEN_AVEC_L_USAGER = "lien-avec-l-usager";

    /** Rôle d'une personne-ressource : personne à joindre, proche aidant, représentant légal… */
    public static final String ROLE_DE_PERSONNE_RESSOURCE = "role-de-personne-ressource";

    /** Système qui a attribué un identifiant à l'usager : I-CLSC, index patient maître… */
    public static final String SYSTEME_SOURCE = "systeme-source";

    /** Catégorie d'une consigne de sécurité : risque au domicile, intervention à deux… */
    public static final String CATEGORIE_DE_CONSIGNE = "categorie-de-consigne-de-securite";

    /**
     * Attribut booléen d'une catégorie de consigne : vrai si elle exige deux intervenants, ce que contrôle
     * l'assignation d'une intervention planifiée (critère 3.5, ADR-0055).
     */
    public static final String ATTRIBUT_EXIGE_DEUX_INTERVENANTS = "exigeDeuxIntervenants";

    private ReferentielsDeLaFiche() {
    }
}
