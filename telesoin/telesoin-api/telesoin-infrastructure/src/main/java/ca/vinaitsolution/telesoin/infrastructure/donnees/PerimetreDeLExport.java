package ca.vinaitsolution.telesoin.infrastructure.donnees;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Ce que l'export complet d'un établissement emporte, table par table, et ce qu'il laisse — avec
 * le motif de chaque exclusion, remis à l'organisme dans le dictionnaire (FONC-S03, FONC-T07).
 *
 * <p>Une table qui porte la colonne {@code etablissement} est exportée d'office, filtrée sur elle :
 * c'est le cas général, et une table de ce genre ajoutée demain y entre sans que personne ait à
 * s'en souvenir. Les autres — tables filles, référentiels communs, définitions publiées — sont
 * classées ici une à une; une table que rien ne classe fait refuser l'export plutôt que d'être
 * omise en silence ou, pire, emportée sans filtre.
 *
 * <p>Le cloisonnement est strict : une ligne n'est emportée que si elle appartient à l'établissement
 * ou à personne. Une version publiée de questionnaire porte son établissement (Liquibase 044), vide
 * pour le catalogue commun. Les règles d'alerte n'en portent pas; une règle dont le protocole est
 * rédigé par un autre établissement est laissée — l'ambiguïté se tranche par la réserve, jamais par
 * la divulgation.
 */
public class PerimetreDeLExport {

    static final String DE_L_ETABLISSEMENT = "établissement";
    static final String COMMUNE = "commune";
    static final String PUBLIEE_OU_COMMUNE = "établissement ou commune";

    private static final String SECRETS = "Secret d'authentification : inutilisable hors de la plateforme, "
            + "et sa sortie affaiblirait la protection des comptes.";
    /*
     * « Aucun autre établissement ne possède ce code » : sous le cloisonnement, une sous-requête ne voit pas les autres
     * établissements, et la garde serait vide. Les seuls codes possédés ailleurs, sans aucune ligne, sont lus avant
     * l'export (CodesDesAutresEtablissements, ADR-0090, ADR-0230) et liés comme des listes jamais vides — même SQL sur
     * PostgreSQL et SQL Server.
     */
    static final String PROTOCOLES_D_AUTRES_ETABLISSEMENTS = "protocolesDAutresEtablissements";
    static final String QUESTIONNAIRES_D_AUTRES_ETABLISSEMENTS = "questionnairesDAutresEtablissements";
    private static final String PROTOCOLE_SANS_AUTRE_PROPRIETAIRE =
            "code_protocole not in (:" + PROTOCOLES_D_AUTRES_ETABLISSEMENTS + ")";
    private static final String QUESTIONNAIRE_SANS_AUTRE_PROPRIETAIRE =
            " not in (:" + QUESTIONNAIRES_D_AUTRES_ETABLISSEMENTS + ")";
    /* Toute la table : « where true » n'est pas du T-SQL, « 1 = 1 » vaut sur chaque SGBD. */
    private static final String TOUTE_LA_TABLE = "1 = 1";

    private static final String ETAT_TECHNIQUE_EPHEMERE = "État technique éphémère du fonctionnement à plusieurs "
            + "instances (ADR-0049) : sessions, verrous des tâches planifiées ou compteurs de quotas, effacés "
            + "d'eux-mêmes en quelques minutes ou heures; ni donnée de l'établissement ni preuve à remettre.";

    private static final Map<String, String> TABLES_EXCLUES = Map.ofEntries(
            Map.entry("databasechangelog", "Historique technique des migrations; sa dernière entrée est la version "
                    + "du schéma inscrite au manifeste."),
            Map.entry("databasechangeloglock", "Verrou technique des migrations."),
            Map.entry("code_de_secours", SECRETS),
            Map.entry("second_facteur", SECRETS),
            Map.entry("question_de_recuperation", SECRETS),
            Map.entry("recuperation_par_questions", SECRETS),
            Map.entry("modele_parametrage", "Modèle de paramétrage de la plateforme, propriété de l'exploitation; "
                    + "son application à l'établissement est exportée (rapport_application_modele)."),
            Map.entry("spring_session", ETAT_TECHNIQUE_EPHEMERE),
            Map.entry("spring_session_attributes", ETAT_TECHNIQUE_EPHEMERE),
            Map.entry("verrou_ordonnanceur", ETAT_TECHNIQUE_EPHEMERE),
            Map.entry("compteur_de_debit", ETAT_TECHNIQUE_EPHEMERE),
            Map.entry("presence_temps_reel", ETAT_TECHNIQUE_EPHEMERE),
            Map.entry("echec_du_flux_analytique", ETAT_TECHNIQUE_EPHEMERE),
            Map.entry("tentative_sur_compte_inconnu", "Registre d'exploitation des tentatives sur un compte inconnu (US-474) : "
                    + "aucun établissement n'y est imputé."),
            Map.entry("cle_des_tentatives", "Clé secrète des empreintes des tentatives, commune à la plateforme."),
            Map.entry("compteur_de_billets", "Compteur des numéros de référence des demandes de soutien de la "
                    + "plateforme (ADR-0105) : un rang par année, commun à tous les établissements, sans donnée de "
                    + "l'établissement; ses demandes, elles, sont exportées."),
            Map.entry("fenetre_de_travaux", "Fenêtres de travaux planifiés de la plateforme (Devis 14.8, 17.1; ADR-0187), "
                    + "communes à tous les établissements; leur portée et les avis adressés à l'établissement, qui en "
                    + "citent l'identifiant, sont exportés."),
            Map.entry("jour_ferie", "Jours fériés du contrat (Devis 14.1, 14.8; ADR-0192), tenus par l'exploitation et "
                    + "communs à tous les établissements; sans donnée de l'établissement."),
            Map.entry("signal_d_alerte", "Registre des incidents d'exploitation de la plateforme (Devis 14.4, ADR-0100) : "
                    + "alertes de la supervision, sans donnée de l'établissement; remis à l'organisme par le rapport "
                    + "d'exploitation."),
            Map.entry("empreinte_d_environnement", "Empreinte d'environnement de la base de la plateforme (Devis 16.12, "
                    + "ADR-0086) : nature et identifiant de la base, sans donnée de l'établissement."),
            Map.entry("secret_de_pseudonymisation", "Sel secret des pseudonymes des vues analytiques (ADR-0098) : "
                    + "commun à la plateforme; le sortir rendrait les pseudonymes rattachables aux usagers."));

    private static final Map<String, String> COLONNES_EXCLUES = Map.of(
            "compte_utilisateur.empreinte_mot_de_passe", SECRETS);

    private static final Map<String, Selection> SELECTIONS_PARTICULIERES = Map.of(
            "etablissement", new Selection("code = :etablissement", DE_L_ETABLISSEMENT),
            "questionnaire_brouillon_question",
            new Selection("brouillon_etablissement = :etablissement", DE_L_ETABLISSEMENT),
            "questionnaire_version",
            new Selection("(etablissement = :etablissement or etablissement is null)", PUBLIEE_OU_COMMUNE),
            "regle_alerte", new Selection(PROTOCOLE_SANS_AUTRE_PROPRIETAIRE, PUBLIEE_OU_COMMUNE),
            "questionnaire_protocole", new Selection(PROTOCOLE_SANS_AUTRE_PROPRIETAIRE
                    + " and code_questionnaire" + QUESTIONNAIRE_SANS_AUTRE_PROPRIETAIRE, PUBLIEE_OU_COMMUNE),
            "module_catalogue", new Selection(TOUTE_LA_TABLE, COMMUNE),
            "module_dependance", new Selection(TOUTE_LA_TABLE, COMMUNE),
            "sante_produit", new Selection(TOUTE_LA_TABLE, COMMUNE),
            // Devis 15.3 (ADR-0038) : les notes de version publiées sont la documentation remise à tous;
            // les brouillons sont des documents de travail de l'exploitation.
            "note_de_version", new Selection("etat = 'PUBLIEE'", COMMUNE));

    /** Tables sans colonne d'établissement, qui suivent leur ligne parente. */
    private static final Map<String, Parent> PARENTS = Map.ofEntries(
            Map.entry("alerte_transition", new Parent("alerte_id", "alerte", "id")),
            Map.entry("attribut_referentiel", new Parent("valeur_id", "valeur_referentiel", "id")),
            Map.entry("libelle_referentiel", new Parent("valeur_id", "valeur_referentiel", "id")),
            Map.entry("compte_role", new Parent("compte", "compte_utilisateur", "identifiant")),
            Map.entry("cycle_de_vie_etat", new Parent("version_id", "cycle_de_vie_version", "id")),
            Map.entry("cycle_de_vie_transition", new Parent("version_id", "cycle_de_vie_version", "id")),
            Map.entry("decision_autorisation_ia", new Parent("autorisation", "autorisation_ia", "identifiant")),
            Map.entry("episode_suivi_transition", new Parent("episode_id", "episode_suivi", "id")),
            Map.entry("equipe_membre", new Parent("equipe_id", "equipe", "identifiant")),
            Map.entry("jeu_seuils", new Parent("usager_id", "usager", "identifiant")),
            Map.entry("jeu_seuils_ligne", new Parent("jeu_seuils_id", "jeu_seuils", "id")),
            Map.entry("note_de_version_element", new Parent("note", "note_de_version", "identifiant")),
            Map.entry("paquet_de_donnees_fichier", new Parent("paquet_id", "paquet_de_donnees", "id")),
            Map.entry("protocole_brouillon_parametre", new Parent("code_protocole", "protocole_brouillon", "code")),
            Map.entry("protocole_brouillon_questionnaire",
                    new Parent("code_protocole", "protocole_brouillon", "code")),
            Map.entry("protocole_brouillon_regle", new Parent("code_protocole", "protocole_brouillon", "code")),
            Map.entry("protocole_version_parametre", new Parent("version_id", "protocole_version", "id")),
            Map.entry("protocole_version_questionnaire", new Parent("version_id", "protocole_version", "id")),
            Map.entry("questionnaire_question",
                    new Parent("questionnaire_version_id", "questionnaire_version", "id")),
            Map.entry("questionnaire_question_choix", new Parent("question_id", "questionnaire_question", "id")),
            Map.entry("questionnaire_regle_reponse",
                    new Parent("questionnaire_version_id", "questionnaire_version", "id")),
            Map.entry("reponse_questionnaire_ligne", new Parent("reponse_id", "reponse_questionnaire", "id")),
            Map.entry("role_permission", new Parent("role_id", "role_etablissement", "id")),
            Map.entry("signalement_evenement_securite", new Parent("evenement", "evenement_securite", "identifiant")),
            Map.entry("inscription_evenement_securite", new Parent("evenement", "evenement_securite", "identifiant")),
            Map.entry("rapport_evenement_securite", new Parent("evenement", "evenement_securite", "identifiant")),
            Map.entry("qualification_detection_securite",
                    new Parent("detection", "detection_securite", "identifiant")),
            Map.entry("sante_consultation_contexte_allergie",
                    new Parent("consultation_id", "sante_consultation", "identifiant")),
            Map.entry("sante_consultation_contexte_medicament",
                    new Parent("consultation_id", "sante_consultation", "identifiant")),
            Map.entry("sante_consultation_contexte_probleme",
                    new Parent("consultation_id", "sante_consultation", "identifiant")),
            Map.entry("session_appel_participant", new Parent("appel_id", "session_appel", "identifiant")),
            Map.entry("synthese_observation", new Parent("synthese_id", "synthese_clinique", "identifiant")),
            Map.entry("synthese_piste", new Parent("synthese_id", "synthese_clinique", "identifiant")),
            Map.entry("synthese_piste_element", new Parent("piste_id", "synthese_piste", "identifiant")),
            Map.entry("synthese_recommandation", new Parent("synthese_id", "synthese_clinique", "identifiant")));

    private record Parent(String colonne, String table, String cle) {
    }

    private record Selection(String filtre, String portee) {
    }

    /** Une table exportée : ses colonnes exportées, et la requête qui n'en lit que la part permise. */
    public record TableExportee(TableDuSchema table, String portee, String filtre) {

        public String fichier() {
            return "donnees/" + table.nom() + ".csv";
        }

        /** La même table en JSON Lines (Devis 22.2, ADR-0038). */
        public String fichierJsonLignes() {
            return "donnees-jsonl/" + table.nom() + ".jsonl";
        }

        public List<String> nomsDesColonnes() {
            return table.colonnes().stream().map(TableDuSchema.ColonneDuSchema::nom).toList();
        }

        /**
         * Le paramètre nommé {@code :etablissement} porte le code de l'établissement exporté; les listes
         * {@code :protocolesDAutresEtablissements} et {@code :questionnairesDAutresEtablissements}, les codes possédés
         * ailleurs.
         */
        public String requete() {
            return "select " + nomsDesColonnes().stream().map(PerimetreDeLExport::cite)
                    .collect(Collectors.joining(", ")) + " from " + cite(table.nom()) + " where " + filtre;
        }
    }

    /** Ce que l'export laisse, et pourquoi — remis tel quel à l'organisme. */
    public record Exclusion(String objet, String motif) {
    }

    /**
     * Les tables à exporter, par ordre alphabétique.
     *
     * @throws IllegalStateException si une table du schéma n'est ni exportable ni exclue
     */
    public List<TableExportee> selectionner(List<TableDuSchema> schema) {
        Map<String, TableDuSchema> parNom = schema.stream()
                .collect(Collectors.toMap(TableDuSchema::nom, Function.identity(), (a, b) -> a, TreeMap::new));
        List<String> nonClassees = parNom.keySet().stream()
                .filter(nom -> !exclue(nom) && selection(nom, parNom) == null).toList();
        if (!nonClassees.isEmpty()) {
            throw new IllegalStateException("Tables ni classées ni exclues du périmètre de l'export : "
                    + String.join(", ", nonClassees));
        }
        List<TableExportee> exportees = new ArrayList<>();
        parNom.values().stream().filter(table -> !exclue(table.nom())).forEach(table -> {
            Selection selection = selection(table.nom(), parNom);
            exportees.add(new TableExportee(sansColonnesExclues(table), selection.portee(), selection.filtre()));
        });
        return exportees;
    }

    public List<Exclusion> exclusions() {
        Map<String, String> toutes = new TreeMap<>(TABLES_EXCLUES);
        toutes.putAll(COLONNES_EXCLUES);
        return toutes.entrySet().stream().map(exclue -> new Exclusion(exclue.getKey(), exclue.getValue())).toList();
    }

    /*
     * Sur SQL Server, Liquibase et Spring Session créent leurs tables en majuscules (DATABASECHANGELOG,
     * SPRING_SESSION) : l'exclusion se reconnaît sans égard à la casse (ADR-0230).
     */
    static boolean exclue(String nom) {
        return TABLES_EXCLUES.containsKey(nom.toLowerCase(Locale.ROOT));
    }

    /** Sélection d'une table, ou {@code null} si elle n'est pas classée. */
    private static Selection selection(String nom, Map<String, TableDuSchema> parNom) {
        Selection particuliere = SELECTIONS_PARTICULIERES.get(nom);
        if (particuliere != null) {
            return particuliere;
        }
        TableDuSchema table = parNom.get(nom);
        if (table != null && table.aLaColonne("etablissement")) {
            return new Selection("etablissement = :etablissement", DE_L_ETABLISSEMENT);
        }
        Parent parent = PARENTS.get(nom);
        Selection duParent = parent == null ? null : selection(parent.table(), parNom);
        if (duParent == null) {
            return null;
        }
        return new Selection(cite(parent.colonne()) + " in (select " + cite(parent.cle()) + " from "
                + cite(parent.table()) + " where " + duParent.filtre() + ")", duParent.portee());
    }

    private static TableDuSchema sansColonnesExclues(TableDuSchema table) {
        Set<String> exclues = COLONNES_EXCLUES.keySet();
        return new TableDuSchema(table.nom(), table.description(), table.colonnes().stream()
                .filter(colonne -> !exclues.contains(table.nom() + "." + colonne.nom())).toList());
    }

    /* Les noms viennent du catalogue de la base, non de l'appelant; on les cite quand même. */
    private static String cite(String identifiant) {
        return '"' + identifiant.replace("\"", "\"\"") + '"';
    }
}
