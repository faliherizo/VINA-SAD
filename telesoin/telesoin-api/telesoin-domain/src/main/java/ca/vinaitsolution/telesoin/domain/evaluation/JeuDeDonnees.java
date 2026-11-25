package ca.vinaitsolution.telesoin.domain.evaluation;

import java.util.List;

/**
 * Jeux de données d'évaluation, avec leur dictionnaire (section 16 de l'avis).
 *
 * <p>Le <strong>dictionnaire est engendré depuis cette énumération</strong>, non rédigé à part : une
 * colonne ajoutée sans description devient une erreur de compilation plutôt qu'un oubli de
 * documentation. C'est ce qui garantit que le dictionnaire remis à l'équipe d'évaluation décrit bien
 * les fichiers qu'elle reçoit, et non une version antérieure.
 */
public enum JeuDeDonnees {

    MESURES("mesures", "Mesures reçues, instrumentales ou saisies", List.of(
            new Colonne("usager", "Identifiant pseudonymisé de l'usager", "texte"),
            new Colonne("version_du_sel", "Version du sel de pseudonymisation sous laquelle « usager » est calculé : "
                    + "deux extractions se recoupent si elles portent la même version (0 : développement)", "entier"),
            new Colonne("etablissement", "Établissement responsable du suivi", "texte"),
            new Colonne("parametre", "Paramètre mesuré, codifié LOINC", "texte"),
            new Colonne("valeur", "Valeur relevée", "décimal"),
            new Colonne("unite", "Unité de la valeur", "texte"),
            new Colonne("prise_a", "Horodatage de la prise de mesure", "horodatage ISO 8601"),
            new Colonne("recue_a", "Horodatage de réception par la plateforme", "horodatage ISO 8601"),
            new Colonne("delai_transmission_secondes",
                    "Écart entre prise et réception — mesure la connectivité du domicile", "entier"),
            new Colonne("mode_collecte",
                    "Automatique, saisie usager, proche, milieu de vie, intervenant, relais "
                            + "téléphonique ou carnet", "texte"),
            new Colonne("appareil", "Numéro de série de l'appareil, si instrumentale", "texte"))),

    MESURES_ATTENDUES("mesures_attendues",
            "Occurrences planifiées par les protocoles et leur devenir", List.of(
            new Colonne("usager", "Identifiant pseudonymisé de l'usager", "texte"),
            new Colonne("version_du_sel", "Version du sel de pseudonymisation sous laquelle « usager » est calculé : "
                    + "deux extractions se recoupent si elles portent la même version (0 : développement)", "entier"),
            new Colonne("etablissement", "Établissement responsable du suivi", "texte"),
            new Colonne("parametre", "Paramètre attendu", "texte"),
            new Colonne("echeance", "Échéance planifiée par le protocole", "horodatage ISO 8601"),
            new Colonne("tolerance_secondes", "Demi-largeur de la fenêtre de tolérance", "entier"),
            new Colonne("statut",
                    "PLANIFIEE, SATISFAITE, NON_PRISE, PRISE_NON_TRANSMISE ou ANNULEE", "texte"),
            new Colonne("resolue_a", "Horodatage de résolution", "horodatage ISO 8601"),
            new Colonne("bascule_retroactive_a",
                    "Horodatage du passage « non prise » à « prise mais non transmise » — distingue "
                            + "un défaut d'adhésion d'un défaut de connectivité",
                    "horodatage ISO 8601"))),

    ALERTES("alertes", "Alertes générées et leur traitement", List.of(
            new Colonne("usager", "Identifiant pseudonymisé de l'usager", "texte"),
            new Colonne("version_du_sel", "Version du sel de pseudonymisation sous laquelle « usager » est calculé : "
                    + "deux extractions se recoupent si elles portent la même version (0 : développement)", "entier"),
            new Colonne("etablissement", "Établissement responsable du suivi", "texte"),
            new Colonne("code_regle", "Règle ayant produit l'alerte", "texte"),
            new Colonne("niveau", "INFORMATION, VIGILANCE, URGENTE ou CRITIQUE", "texte"),
            new Colonne("parametre", "Paramètre à l'origine de l'alerte", "texte"),
            new Colonne("valeur_declenchante", "Valeur ayant déclenché l'alerte", "décimal"),
            new Colonne("seuil_borne_inferieure",
                    "Borne basse du seuil EN VIGUEUR À LA GÉNÉRATION", "décimal"),
            new Colonne("seuil_borne_superieure",
                    "Borne haute du seuil EN VIGUEUR À LA GÉNÉRATION", "décimal"),
            new Colonne("version_seuils", "Version du jeu de seuils appliqué", "entier"),
            new Colonne("generee_a", "Horodatage de génération", "horodatage ISO 8601"),
            new Colonne("consultee_a", "Horodatage de première consultation", "horodatage ISO 8601"),
            new Colonne("prise_en_charge_a", "Horodatage de prise en charge", "horodatage ISO 8601"),
            new Colonne("fermee_a", "Horodatage de fermeture", "horodatage ISO 8601"),
            new Colonne("etat", "État courant de l'alerte", "texte"),
            new Colonne("disposition",
                    "Code du motif documenté à la fermeture (référentiel de l'établissement)", "texte"),
            new Colonne("faux_positif",
                    "Vrai si le motif retenu à la fermeture était un faux positif — décidé alors, non rejugé",
                    "booléen"))),

    SUIVIS("suivis", "Épisodes de suivi et motifs d'interruption", List.of(
            new Colonne("usager", "Identifiant pseudonymisé de l'usager", "texte"),
            new Colonne("version_du_sel", "Version du sel de pseudonymisation sous laquelle « usager » est calculé : "
                    + "deux extractions se recoupent si elles portent la même version (0 : développement)", "entier"),
            new Colonne("etablissement", "Établissement responsable du suivi", "texte"),
            new Colonne("code_protocole", "Protocole appliqué", "texte"),
            new Colonne("version_protocole", "Version du protocole", "entier"),
            new Colonne("etat",
                    "Un des onze états de la section 17.4, dont les motifs d'interruption", "texte"),
            new Colonne("active_a", "Début du suivi", "horodatage ISO 8601"),
            new Colonne("cloture_a", "Fin du suivi, si close", "horodatage ISO 8601")));

    private final String nom;
    private final String description;
    private final List<Colonne> colonnes;

    JeuDeDonnees(String nom, String description, List<Colonne> colonnes) {
        this.nom = nom;
        this.description = description;
        this.colonnes = List.copyOf(colonnes);
    }

    /** Description d'une colonne. Aucune colonne ne peut exister sans elle. */
    public record Colonne(String nom, String description, String type) {
    }

    public String nom() {
        return nom;
    }

    public String description() {
        return description;
    }

    public List<Colonne> colonnes() {
        return colonnes;
    }

    public List<String> entetes() {
        return colonnes.stream().map(Colonne::nom).toList();
    }

    public static JeuDeDonnees parNom(String nom) {
        return java.util.Arrays.stream(values())
                .filter(jeu -> jeu.nom.equalsIgnoreCase(nom))
                .findFirst()
                .orElseThrow(() -> new ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable(
                        "Jeu de données inconnu : " + nom));
    }
}
