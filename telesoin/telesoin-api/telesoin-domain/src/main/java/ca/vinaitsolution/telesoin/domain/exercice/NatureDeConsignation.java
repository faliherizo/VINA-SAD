package ca.vinaitsolution.telesoin.domain.exercice;

/**
 * Ce que désigne une règle de consignation (Devis 4.1, 4.7; ADR-0039) : un type de note, ou un
 * formulaire clinique dont les fiches se consignent.
 *
 * <p>Liste technique, non métier : elle dit à quel catalogue appartient la référence d'une règle
 * (valeur du référentiel des types d'intervention, ou code de formulaire). Les catégories
 * d'intervenants elles-mêmes restent des valeurs de référentiel, jamais des constantes.
 */
public enum NatureDeConsignation {
    /** Référence : identifiant d'une valeur du référentiel « type-d-intervention ». */
    TYPE_DE_NOTE,
    /** Référence : code d'un formulaire destiné à l'intervenant. */
    FICHE_DE_FORMULAIRE
}
