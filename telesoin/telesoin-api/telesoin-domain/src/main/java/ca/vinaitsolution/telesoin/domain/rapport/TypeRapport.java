package ca.vinaitsolution.telesoin.domain.rapport;

import java.util.List;

/**
 * Catalogue des rapports offerts (section 8 : « la production de rapports »).
 *
 * <p>Décision d'architecture AD-26. Un rapport est une <strong>lecture des mêmes faits</strong> que
 * l'extraction d'évaluation, agrégée pour être lue par un gestionnaire. Il n'existe aucun magasin
 * d'agrégats tenu à jour en parallèle : un rapport qui contredirait l'extraction serait pire que pas
 * de rapport, puisqu'il ferait douter des deux.
 *
 * <p>Conséquence pratique : un rapport est toujours recalculé, jamais servi depuis un cache. Sur la
 * volumétrie du projet — environ 400 usagers — c'est instantané, et cela dispense d'une mécanique
 * d'invalidation dont chaque défaut produirait un chiffre faux affiché avec assurance.
 *
 * <p>Comme pour les jeux de données, les colonnes sont déclarées ici : une colonne sans description
 * est une erreur de compilation, pas un oubli de documentation.
 */
public enum TypeRapport {

    ACTIVITE_CLINIQUE("activite_clinique", "Activité clinique par équipe",
            "Charge d'intervention documentée, par équipe et par type d'intervention.", List.of(
            new ColonneRapport("equipe", "Équipe responsable de l'épisode", "texte"),
            new ColonneRapport("type_intervention", "Nature de l'intervention", "texte"),
            new ColonneRapport("nombre", "Nombre d'interventions consignées", "entier"),
            new ColonneRapport("duree_totale_minutes", "Durée cumulée", "entier"),
            new ColonneRapport("usagers_rejoints", "Usagers distincts touchés", "entier"))),

    ADHESION("adhesion", "Adhésion au protocole",
            "Occurrences attendues et leur devenir, par protocole. Distingue le défaut d'adhésion "
                    + "du défaut de connectivité — la réponse à donner n'est pas la même.", List.of(
            new ColonneRapport("code_protocole", "Protocole appliqué", "texte"),
            new ColonneRapport("attendues", "Occurrences échues sur la période", "entier"),
            new ColonneRapport("satisfaites", "Transmises dans la fenêtre", "entier"),
            new ColonneRapport("non_prises", "Jamais prises — adhésion de l'usager", "entier"),
            new ColonneRapport("prises_non_transmises",
                    "Prises mais reçues hors fenêtre — connectivité du domicile", "entier"),
            new ColonneRapport("taux_transmission_pourcent", "Part des occurrences satisfaites",
                    "décimal"))),

    ALERTES("alertes", "Alertes et délais de prise en charge",
            "Volume, niveaux, délais de prise en charge et part de faux positifs.", List.of(
            new ColonneRapport("niveau", "INFORMATION, VIGILANCE, URGENTE ou CRITIQUE", "texte"),
            new ColonneRapport("generees", "Alertes générées sur la période", "entier"),
            new ColonneRapport("prises_en_charge", "Alertes prises en charge", "entier"),
            new ColonneRapport("delai_median_minutes",
                    "Délai médian entre génération et prise en charge", "entier"),
            new ColonneRapport("faux_positifs", "Fermées avec la disposition FAUX_POSITIF", "entier"))),

    PARC("parc", "État du parc d'appareils",
            "Répartition des appareils par famille et par état, et rotation constatée.", List.of(
            new ColonneRapport("famille", "Famille d'appareil", "texte"),
            new ColonneRapport("etat", "État logistique", "texte"),
            new ColonneRapport("nombre", "Nombre d'appareils", "entier"),
            new ColonneRapport("reattributions", "Réattributions cumulées", "entier"))),

    UTILISATION("utilisation", "Utilisation de la plateforme",
            "Actes tracés par acte et par auteur — répond à la question 9 de l'avis.", List.of(
            new ColonneRapport("acte", "Acte journalisé", "texte"),
            new ColonneRapport("clinique", "L'acte rend-il son auteur « intervenant actif »", "booléen"),
            new ColonneRapport("occurrences", "Nombre d'exécutions", "entier"),
            new ColonneRapport("auteurs_distincts", "Auteurs distincts", "entier")));

    private final String code;
    private final String titre;
    private final String description;
    private final List<ColonneRapport> colonnes;

    TypeRapport(String code, String titre, String description, List<ColonneRapport> colonnes) {
        this.code = code;
        this.titre = titre;
        this.description = description;
        this.colonnes = List.copyOf(colonnes);
    }

    public String code() {
        return code;
    }

    public String titre() {
        return titre;
    }

    public String description() {
        return description;
    }

    public List<ColonneRapport> colonnes() {
        return colonnes;
    }

    public record ColonneRapport(String nom, String description, String type) {
    }
}
