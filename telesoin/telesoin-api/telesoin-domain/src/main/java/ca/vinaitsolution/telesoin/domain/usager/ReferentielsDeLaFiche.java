package ca.vinaitsolution.telesoin.domain.usager;

import static ca.vinaitsolution.telesoin.domain.referentiel.SemenceDeValeur.de;

import ca.vinaitsolution.telesoin.domain.referentiel.TypeDeReferentiel;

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

    /** Milieu de vie de l'usager : domicile, RPA, RI, RTF, CHSLD… (addenda 1, Q15; ADR-0172). */
    public static final String MILIEU_DE_VIE = "milieu-de-vie";

    /**
     * Milieux de vie d'un usager du SAD (addenda 1, Q15; critères 3.2, 5.2 et 8.3; ADR-0172). Le code n'en lit aucune
     * valeur particulière : il les montre et les compare. Les valeurs de départ sont les milieux que nomme la réponse à
     * Q15 et le continuum du Devis (8.3) — domicile, RPA, RI, RTF —, le CHSLD et « autre »; l'établissement les renomme,
     * les complète ou les désactive sans livraison. Déclarées au domaine, pour que les scénarios essaient les valeurs
     * mêmes que l'application sème, et qu'un établissement existant les reçoive au complément de la semence (ADR-0169).
     */
    public static TypeDeReferentiel milieuDeVie() {
        return TypeDeReferentiel.declarer(MILIEU_DE_VIE, "usager").valeurs(
                de("DOMICILE", "Domicile").enAnglais("Home"),
                de("RPA", "Résidence privée pour aînés (RPA)").enAnglais("Private seniors' residence"),
                de("RI", "Ressource intermédiaire (RI)").enAnglais("Intermediate resource"),
                de("RTF", "Ressource de type familial (RTF)").enAnglais("Family-type resource"),
                de("CHSLD", "Centre d'hébergement et de soins de longue durée (CHSLD)")
                        .enAnglais("Residential and long-term care centre"),
                de("AUTRE", "Autre milieu de vie").enAnglais("Other living environment"));
    }

    private ReferentielsDeLaFiche() {
    }
}
