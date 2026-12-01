package ca.vinaitsolution.telesoin.domain.rapport;

import ca.vinaitsolution.telesoin.domain.plateforme.CleDeFonctionnalite;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import java.util.List;
import java.util.Optional;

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

    ADHESION(Modules.TELESURVEILLANCE, "adhesion", "Adhésion au protocole",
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

    ALERTES(Modules.TELESURVEILLANCE, "alertes", "Alertes et délais de prise en charge",
            "Volume, niveaux, délais de prise en charge et part de faux positifs.", List.of(
            new ColonneRapport("niveau", "INFORMATION, VIGILANCE, URGENTE ou CRITIQUE", "texte"),
            new ColonneRapport("generees", "Alertes générées sur la période", "entier"),
            new ColonneRapport("prises_en_charge", "Alertes prises en charge", "entier"),
            new ColonneRapport("delai_median_minutes",
                    "Délai médian entre génération et prise en charge", "entier"),
            new ColonneRapport("faux_positifs", "Fermées sur un motif de faux positif", "entier"))),

    /*
     * Critère 2.3 du Devis (ADR-0029) : trois intervalles mesurés depuis la réception, chacun sur les
     * seules demandes qui ont atteint le jalon — une demande encore sans assignation n'a pas de délai
     * d'assignation, et la compter pour zéro flatterait le service.
     */
    DELAIS_DES_DEMANDES("delais_des_demandes", "Délais des demandes de services",
            "Délais entre la réception d'une demande et son assignation, sa première intervention et sa prise "
                    + "en charge, par service et par territoire, pour les demandes reçues sur la période.", List.of(
            new ColonneRapport("service", "Service demandé", "texte"),
            new ColonneRapport("territoire", "Territoire de la demande; vide si non rattachée", "texte"),
            new ColonneRapport("intervalle", "Réception → assignation, première intervention ou prise en charge",
                    "texte"),
            new ColonneRapport("demandes", "Demandes ayant atteint le jalon", "entier"),
            new ColonneRapport("moyenne_heures", "Délai moyen", "décimal"),
            new ColonneRapport("mediane_heures", "Délai médian", "décimal"),
            new ColonneRapport("percentile_75_heures", "75e percentile du délai", "décimal"),
            new ColonneRapport("percentile_90_heures", "90e percentile du délai", "décimal"))),

    /*
     * Addenda 1, Q33 (ADR-0175) : les cibles de Santé Québec applicables au SAD. L'attente commence à la réception de
     * la demande et prend fin à sa première intervention (jalon du critère 2.3) ou à sa clôture sans service —
     * définitions à valider par l'organisme. Chaque ligne se compare à la cible que l'établissement a fixée.
     */
    USAGERS_EN_ATTENTE_PREMIER_SERVICE("usagers_en_attente_premier_service",
            "Usagers en attente d'un premier service",
            "Usagers dont une demande attend sa première intervention à la fin de la période, pour l'établissement, "
                    + "par programme-service, par service (liste d'attente) et par priorité, comparés à la cible "
                    + "de l'établissement.", List.of(
            new ColonneRapport("niveau", "ETABLISSEMENT, PROGRAMME, SERVICE ou PRIORITE", "texte"),
            new ColonneRapport("regroupement", "Programme-service, service ou priorité; vide pour l'établissement",
                    "texte"),
            new ColonneRapport("usagers_en_attente", "Usagers distincts en attente d'un premier service", "entier"),
            new ColonneRapport("demandes_en_attente", "Demandes reçues, ni servies ni closes à la date", "entier"),
            new ColonneRapport("inscrites_en_liste", "Demandes en attente inscrites sur la liste de leur service",
                    "entier"),
            new ColonneRapport("statistique_ciblee", "Statistique comparée à la cible (NOMBRE)", "texte"),
            new ColonneRapport("cible", "Cible en vigueur à la date; vide si elle est à fixer", "décimal"),
            new ColonneRapport("ecart", "Usagers en attente moins la cible, signé; vide si la cible est à fixer",
                    "décimal"),
            new ColonneRapport("statut_cible", "ATTEINTE, NON_ATTEINTE ou A_FIXER", "texte"))),

    DUREE_ATTENTE_PREMIER_SERVICE("duree_attente_premier_service", "Durée de l'attente d'un premier service",
            "Attente en cours à la fin de la période et attente écoulée jusqu'au premier service pour les demandes "
                    + "servies sur la période : moyenne, médiane, 90e percentile et répartition par tranche, comparées "
                    + "à la cible de l'établissement.", List.of(
            new ColonneRapport("niveau", "ETABLISSEMENT, PROGRAMME, SERVICE ou PRIORITE", "texte"),
            new ColonneRapport("regroupement", "Programme-service, service ou priorité; vide pour l'établissement",
                    "texte"),
            new ColonneRapport("attente", "EN_COURS à la date, ou ECOULEE jusqu'au premier service", "texte"),
            new ColonneRapport("demandes", "Demandes mesurées", "entier"),
            new ColonneRapport("moyenne_jours", "Attente moyenne, en jours", "décimal"),
            new ColonneRapport("mediane_jours", "Attente médiane, en jours", "décimal"),
            new ColonneRapport("percentile_90_jours", "90e percentile de l'attente, en jours", "décimal"),
            new ColonneRapport("jusqu_a_30_jours", "Demandes ayant attendu 30 jours ou moins", "entier"),
            new ColonneRapport("de_31_a_90_jours", "Demandes ayant attendu de 31 à 90 jours", "entier"),
            new ColonneRapport("de_91_a_180_jours", "Demandes ayant attendu de 91 à 180 jours", "entier"),
            new ColonneRapport("de_181_a_365_jours", "Demandes ayant attendu de 181 à 365 jours", "entier"),
            new ColonneRapport("plus_de_365_jours", "Demandes ayant attendu plus de 365 jours", "entier"),
            new ColonneRapport("statistique_ciblee", "Statistique comparée à la cible : MOYENNE, MEDIANE ou "
                    + "PERCENTILE_90; vide si la cible est à fixer", "texte"),
            new ColonneRapport("cible", "Cible en vigueur à la date, en jours; vide si elle est à fixer", "décimal"),
            new ColonneRapport("ecart", "Statistique ciblée moins la cible, en jours, signée; vide sans cible",
                    "décimal"),
            new ColonneRapport("statut_cible", "ATTEINTE, NON_ATTEINTE, SANS_MESURE ou A_FIXER", "texte"))),

    PARC(Modules.OBJETS_CONNECTES, "parc", "État du parc d'appareils",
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

    private static final CleDeModule MODULE_DES_RAPPORTS = new CleDeModule("rapports");

    private final CleDeModule moduleRequis;
    private final String code;
    private final String titre;
    private final String description;
    private final List<ColonneRapport> colonnes;

    TypeRapport(String code, String titre, String description, List<ColonneRapport> colonnes) {
        this(null, code, titre, description, colonnes);
    }

    /**
     * Un rapport qui ne lit que les faits d'un module facultatif (ADR-0166) : il n'est offert qu'aux établissements
     * qui ont ce module. Les autres le lisent dans le seul module des rapports.
     */
    TypeRapport(CleDeModule moduleRequis, String code, String titre, String description,
                List<ColonneRapport> colonnes) {
        this.moduleRequis = moduleRequis;
        this.code = code;
        this.titre = titre;
        this.description = description;
        this.colonnes = List.copyOf(colonnes);
    }

    /**
     * La fonctionnalité du module des rapports que ce type constitue (US-567, ADR-0167) : l'exploitation peut retirer
     * un rapport dont l'établissement n'a pas besoin. « delais_des_demandes » devient « delaisDesDemandes ».
     */
    public CleDeFonctionnalite fonctionnalite() {
        StringBuilder nom = new StringBuilder();
        boolean majuscule = false;
        for (char lettre : code.toCharArray()) {
            if (lettre == '_') {
                majuscule = true;
            } else {
                nom.append(majuscule ? Character.toUpperCase(lettre) : lettre);
                majuscule = false;
            }
        }
        return new CleDeFonctionnalite(MODULE_DES_RAPPORTS, nom.toString());
    }

    /** Le module facultatif dont le rapport lit les faits, s'il en a un. */
    public Optional<CleDeModule> moduleRequis() {
        return Optional.ofNullable(moduleRequis);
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

    /** Modules facultatifs que lisent certains rapports; une classe à part, qu'un énuméré peut citer. */
    private static final class Modules {
        static final CleDeModule TELESURVEILLANCE = new CleDeModule("telesurveillance");
        static final CleDeModule OBJETS_CONNECTES = new CleDeModule("objets-connectes");
    }
}
