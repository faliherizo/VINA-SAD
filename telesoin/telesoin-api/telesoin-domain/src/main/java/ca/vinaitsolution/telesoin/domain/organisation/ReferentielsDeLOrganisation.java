package ca.vinaitsolution.telesoin.domain.organisation;

import static ca.vinaitsolution.telesoin.domain.referentiel.SemenceDeValeur.de;

import ca.vinaitsolution.telesoin.domain.referentiel.TypeDeReferentiel;

/**
 * Clés des référentiels que déclare le module d'organisation (ADR-0004, ADR-0024).
 *
 * <p>Programmes, services et types d'unité sont des <strong>listes</strong>, non des structures : ils
 * n'ont ni hiérarchie propre ni rattachement à porter, et l'établissement doit pouvoir en ajouter un
 * sans livraison (critère 12.1). Le territoire et l'unité, eux, portent des rattachements que les
 * droits, la planification et les rapports interrogeront : ce sont des entités.
 */
public final class ReferentielsDeLOrganisation {

    /** Programmes-services du cadre normatif I-CLSC du SAD : SAPA, DP, DI-TSA, santé physique… */
    public static final String PROGRAMME = "programme";

    /** Services offerts par une unité : soins infirmiers, aide à domicile… */
    public static final String SERVICE_OFFERT = "service-offert";

    /**
     * Attribut booléen du service offert, vrai par défaut : faux, le service n'est pas une prestation du SAD et ses
     * interventions ne produisent pas de statistique pour I-CLSC (addenda 1, Q22; ADR-0170).
     */
    public static final String ATTRIBUT_PRESTATION_SAD = "prestationSad";

    /** Types d'unité administrative : CLSC, point de service, port d'attache. */
    public static final String TYPE_D_UNITE = "type-d-unite-administrative";

    /**
     * Programmes clientèles (critère 12.1 du Devis, ADR-0024), dont relèvent les usagers. Le code n'en
     * lit aucun attribut : il les compte et les montre. Les valeurs de départ sont les programmes-services du
     * cadre normatif I-CLSC du SAD (addenda 1, Q12, US-564), DP et DI-TSA séparés; l'établissement en ajoute
     * d'autres sans livraison. « DP-DI-TSA », valeur de départ des versions précédentes, reste chez les
     * établissements qui l'ont : leurs usagers y sont rattachés, et seul l'établissement sait lesquels relèvent
     * de la DP ou de la DI-TSA — il les reclasse, puis la désactive (ADR-0169).
     */
    public static TypeDeReferentiel programme() {
        return TypeDeReferentiel.declarer(PROGRAMME, "organisation").valeurs(
                de("SAPA", "Soutien à l'autonomie des personnes âgées (SAPA)")
                        .enAnglais("Support for the autonomy of seniors"),
                de("DP", "Déficience physique (DP)").enAnglais("Physical disability"),
                de("DI_TSA", "Déficience intellectuelle et trouble du spectre de l'autisme (DI-TSA)")
                        .enAnglais("Intellectual disability and autism spectrum disorder"),
                de("SANTE_PHYSIQUE", "Santé physique").enAnglais("Physical health"),
                de("SOINS_PALLIATIFS", "Soins palliatifs et de fin de vie").enAnglais("Palliative and end-of-life care"),
                de("SANTE_MENTALE", "Santé mentale").enAnglais("Mental health"),
                de("SERVICES_GENERAUX", "Services généraux").enAnglais("General services"));
    }

    private ReferentielsDeLOrganisation() {
    }
}
