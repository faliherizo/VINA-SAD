package ca.vinaitsolution.telesoin.domain.exercice;

/**
 * Ce que désigne une règle de consignation (Devis 4.1, 4.7; ADR-0039, ADR-0056) : la catégorie
 * d'information clinique dont la règle décide — type de note, formulaire clinique, type de plan
 * d'intervention, paramètre mesuré, ou l'un des volets du dossier de santé (problèmes, allergies,
 * médication, consultations : US-452), l'administration d'un médicament par une voie et le suivi infirmier de la
 * médication (US-561).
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
    PARAMETRE_DE_MESURE("saisir ce paramètre pour un usager"),
    /** Référence : le volet entier ({@link #REFERENCE_DU_VOLET}); vaut pour consigner, résoudre et retirer (US-452). */
    PROBLEME_DE_SANTE("tenir la liste des problèmes de santé"),
    /** Référence : le volet entier; vaut pour consigner, réviser et déclarer « aucune allergie connue ». */
    ALLERGIE("tenir le volet allergique"),
    /** Référence : le volet entier; vaut pour consigner et arrêter une ligne de médication. */
    MEDICATION("tenir le profil médicamenteux"),
    /** Référence : le volet entier; vaut pour consigner, conclure et rectifier une consultation. */
    CONSULTATION("consigner les consultations"),
    /**
     * Référence : identifiant d'une valeur du référentiel « voie-d-administration » (addenda 1, Q40; ADR-0176). L'acte
     * délégué d'administrer — consigner une prise donnée ou non donnée, ou son addendum — par cette voie.
     */
    ADMINISTRATION_DE_MEDICAMENT("administrer un médicament par cette voie"),
    /** Référence : le volet entier; vaut pour consigner le suivi infirmier de la médication et ses addenda (Q40). */
    SUIVI_DE_LA_MEDICATION("assurer le suivi infirmier de la médication");

    /**
     * La référence unique d'une nature qui règle un volet entier du dossier de santé : l'établissement décide
     * qui tient la liste des problèmes, le volet allergique, le profil médicamenteux ou les consultations, non
     * chaque ligne — une ligne n'a pas de type avant d'être écrite.
     */
    public static final String REFERENCE_DU_VOLET = "volet";

    private final String geste;

    NatureDeConsignation(String geste) {
        this.geste = geste;
    }

    /** Le geste que la règle ouvre ou refuse, en clair : ce que dit le refus. */
    public String geste() {
        return geste;
    }
}
