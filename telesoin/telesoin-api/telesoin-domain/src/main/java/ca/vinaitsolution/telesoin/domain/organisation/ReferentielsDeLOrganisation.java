package ca.vinaitsolution.telesoin.domain.organisation;

/**
 * Clés des référentiels que déclare le module d'organisation (ADR-0004, ADR-0024).
 *
 * <p>Programmes, services et types d'unité sont des <strong>listes</strong>, non des structures : ils
 * n'ont ni hiérarchie propre ni rattachement à porter, et l'établissement doit pouvoir en ajouter un
 * sans livraison (critère 12.1). Le territoire et l'unité, eux, portent des rattachements que les
 * droits, la planification et les rapports interrogeront : ce sont des entités.
 */
public final class ReferentielsDeLOrganisation {

    /** Programmes clientèles : SAPA, DP-DI-TSA, santé physique… */
    public static final String PROGRAMME = "programme";

    /** Services offerts par une unité : soins infirmiers, aide à domicile… */
    public static final String SERVICE_OFFERT = "service-offert";

    /** Types d'unité administrative : CLSC, point de service, port d'attache. */
    public static final String TYPE_D_UNITE = "type-d-unite-administrative";

    private ReferentielsDeLOrganisation() {
    }
}
