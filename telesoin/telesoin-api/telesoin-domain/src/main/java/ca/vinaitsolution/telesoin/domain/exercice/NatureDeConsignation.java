package ca.vinaitsolution.telesoin.domain.exercice;

/**
 * Ce que désigne une règle de consignation (Devis 4.1, 4.7; ADR-0039, ADR-0056) : la catégorie
 * d'information clinique dont la règle décide — type de note, formulaire clinique, type de plan
 * d'intervention ou paramètre mesuré.
 *
 * <p>Liste technique, non métier : elle dit à quel catalogue appartient la référence d'une règle. Les
 * catégories d'intervenants elles-mêmes restent des valeurs de référentiel, jamais des constantes. Une
 * catégorie nouvelle s'ajoute en fin de liste, avec le catalogue qui en vérifie les références
 * ({@code CatalogueDeConsignation}).
 */
public enum NatureDeConsignation {
    /** Référence : identifiant d'une valeur du référentiel « type-d-intervention ». */
    TYPE_DE_NOTE("consigner ce type de note"),
    /** Référence : code d'un formulaire destiné à l'intervenant. */
    FICHE_DE_FORMULAIRE("remplir ce formulaire"),
    /** Référence : identifiant d'une valeur du référentiel « type-de-plan » (ADR-0056). */
    TYPE_DE_PLAN("rédiger ce type de plan d'intervention"),
    /** Référence : nom du paramètre mesuré, saisi par un intervenant pour l'usager (ADR-0056). */
    PARAMETRE_DE_MESURE("saisir ce paramètre pour un usager");

    private final String geste;

    NatureDeConsignation(String geste) {
        this.geste = geste;
    }

    /** Le geste que la règle ouvre ou refuse, en clair : ce que dit le refus. */
    public String geste() {
        return geste;
    }
}
