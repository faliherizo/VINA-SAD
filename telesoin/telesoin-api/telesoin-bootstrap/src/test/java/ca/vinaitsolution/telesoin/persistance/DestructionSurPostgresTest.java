package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.alerte.Alerte;
import ca.vinaitsolution.telesoin.domain.alerte.DepotAlertes;
import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.alerte.SignalementAlerte;
import ca.vinaitsolution.telesoin.domain.cyclevie.DefinitionDeCycleDeVie;
import ca.vinaitsolution.telesoin.domain.identite.EmpreinteMotDePasse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import ca.vinaitsolution.telesoin.domain.tache.CycleDeVieDesTaches;
import ca.vinaitsolution.telesoin.domain.tache.DepotTaches;
import ca.vinaitsolution.telesoin.domain.tache.OrigineTache;
import ca.vinaitsolution.telesoin.domain.tache.Tache;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * FONC-S06, FONC-S07 (Contrat 10.23.06) — sur la vraie base : la destruction efface réellement les
 * lignes visées, tables filles et secrets compris, et aucune autre; le journal d'effacement et
 * l'attestation disent ce qui a été fait; les verrous en ajout seul du journal (041) et du registre
 * de sécurité (046) ne cèdent qu'à une destruction de fin de contrat en cours, et à nulle autre.
 */
@AutoConfigureMockMvc
@DisplayName("Destruction des renseignements sur PostgreSQL (FONC-S06, FONC-S07)")
class DestructionSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final Set<String> CONSERVEES_A_LA_FIN = Set.of("etablissement", "contrat_etablissement",
            "instruction_destruction", "journal_effacement", "journal_effacement_table", "piece_visee_par_destruction");

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private DepotEtablissements etablissements;
    @Autowired private org.springframework.transaction.PlatformTransactionManager transactions;
    @Autowired private DepotAlertes alertes;
    @Autowired private DepotEpisodesSuivi episodes;
    @Autowired private DepotTaches taches;
    @Autowired private EmpreinteMotDePasse empreintes;

    private static final String MOT_DE_PASSE = "Destruction-2026!";

    private static MockHttpServletRequestBuilder exploitation(MockHttpServletRequestBuilder requete) {
        return requete.header("X-Telesoin-Utilisateur", "exploitation")
                .header("X-Telesoin-Etablissement", "SQ-CN")
                .header("X-Telesoin-Roles", "ROLE_TS_SUPER_ADMIN")
                .contentType(MediaType.APPLICATION_JSON);
    }

    private static MockHttpServletRequestBuilder administration(MockHttpServletRequestBuilder requete,
                                                               IdentifiantEtablissement etablissement) {
        return requete.header("X-Telesoin-Utilisateur", "admin." + etablissement.code())
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", "ROLE_TS_ADMINISTRATION")
                .contentType(MediaType.APPLICATION_JSON);
    }

    /**
     * Un usager, sa réponse, son alerte et son épisode avec leur première transition, sa synthèse avec
     * observation, piste, élément et recommandation, son compte, son second facteur, une entrée de
     * journal, sa tâche démarrée (ouverture et démarrage à l'historique). Les transitions et les éléments
     * de synthèse sont en ajout seul (FONC-T02, Liquibase 062), l'historique des tâches aussi (DYN-08, 067).
     */
    private UUID peupler(IdentifiantEtablissement etablissement, String marque) {
        UUID usager = UUID.randomUUID();
        Timestamp maintenant = Timestamp.from(Instant.now());
        jdbc.update("insert into usager (identifiant, etablissement, nam, nom, prenom, date_naissance, source, "
                        + "creee_a, creee_par) values (?, ?, ?, ?, ?, ?, 'DOSSIER_CLINIQUE', ?, 'essai')",
                usager, etablissement.code(), "N" + UUID.randomUUID().toString().substring(0, 8), "Nom-" + marque, "Prenom-" + marque,
                java.sql.Date.valueOf(LocalDate.of(1950, 1, 2)), maintenant);
        UUID reponse = UUID.randomUUID();
        jdbc.update("insert into reponse_questionnaire (id, usager_id, etablissement, code_questionnaire, "
                + "numero_version, repondue_a, auteur, mode_collecte) values (?, ?, ?, 'MPOC-SYMPTOMES', 1, ?, "
                + "'essai', 'SAISIE_USAGER')", reponse, usager, etablissement.code(), maintenant);
        jdbc.update("insert into reponse_questionnaire_ligne (reponse_id, code_question, valeur) values (?, 'Q1', ?)",
                reponse, "reponse-" + marque);
        UUID synthese = UUID.randomUUID();
        jdbc.update("insert into synthese_clinique (identifiant, usager_id, etablissement, declencheur, redigee_a, "
                        + "fenetre_debut, fenetre_fin, sources_lues, niveau, resume, signature, resume_usager) "
                        + "values (?, ?, ?, 'DEMANDE', ?, ?, ?, 1, 'FAIBLE', ?, 'essai', 'pour l''usager')",
                synthese, usager, etablissement.code(), maintenant, maintenant, maintenant, "resume-" + marque);
        UUID piste = UUID.randomUUID();
        jdbc.update("insert into synthese_piste (identifiant, synthese_id, rang, intitule, raisonnement, certitude) "
                + "values (?, ?, 1, 'piste', 'raisonnement', 'FAIBLE')", piste, synthese);
        jdbc.update("insert into synthese_piste_element (piste_id, rang, element) values (?, 1, ?)",
                piste, "element-" + marque);
        jdbc.update("insert into synthese_observation (identifiant, synthese_id, rang, sujet, constat, appui) "
                + "values (?, ?, 0, 'sujet', 'constat', 'appui')", UUID.randomUUID(), synthese);
        jdbc.update("insert into synthese_recommandation (identifiant, synthese_id, rang, libelle, delai_heures, "
                + "justification) values (?, ?, 0, 'libelle', 24, 'justification')", UUID.randomUUID(), synthese);
        alertes.enregistrer(Alerte.generer(new SignalementAlerte(new IdentifiantUsager(usager), etablissement,
                "SPO2-BAS", "Saturation basse", NiveauAlerte.URGENTE, Parametre.SATURATION_OXYGENE, null, null, 1,
                null, null), Instant.now()));
        episodes.enregistrer(EpisodeSuivi.activer(new OuvertureEpisode(new IdentifiantUsager(usager), etablissement,
                "MPOC-STD", 1, null), Instant.now(), "essai"));
        DefinitionDeCycleDeVie cycle = DefinitionDeCycleDeVie.publier(CycleDeVieDesTaches.DECLARATION,
                CycleDeVieDesTaches.DECLARATION.parDefaut(),
                new DefinitionDeCycleDeVie.Publication(1, "plateforme", Instant.EPOCH, permission -> true));
        Tache tache = Tache.ouvrir(new Tache.Ouverture(new IdentifiantUsager(usager), etablissement, "Rappeler",
                Instant.now(), "essai", null, OrigineTache.MANUELLE, null, "essai"), cycle, Instant.now());
        tache.transiter(cycle, new Tache.Passage("DEMARRER", "motif-" + marque, "essai", Instant.now()));
        taches.enregistrer(tache);
        String compte = "compte-" + marque;
        jdbc.update("insert into compte_utilisateur (identifiant, identifiant_metier, etablissement, nom_affichage, "
                        + "empreinte_mot_de_passe, actif, echecs_consecutifs, mot_de_passe_a_changer, creee_a) "
                        + "values (?, ?, ?, 'Compte', 'empreinte', true, 0, false, ?)",
                compte, usager.toString(), etablissement.code(), maintenant);
        jdbc.update("insert into compte_role (compte, role) values (?, 'ROLE_TS_USAGER')", compte);
        jdbc.update("insert into second_facteur (compte, secret, etat, echecs_consecutifs) values (?, ?, 'ACTIF', 0)",
                compte, "secret-totp-" + marque);
        jdbc.update("insert into journal_utilisation (id, etablissement, auteur, acte, usager_id, survenu_a, duree_ms, "
                + "reussi) values (?, ?, 'essai', 'CONSULTER_DOSSIER', ?, ?, 1, true)", UUID.randomUUID(),
                etablissement.code(), usager, maintenant);
        // Lot A1 (071) : structure, port d'attache, rattachement et paramètre local de l'établissement.
        StructureSadDEssai.peupler(jdbc, etablissement, usager, marque);
        // Lot B1 (073) : fiche SAD, ses listes, son historique en ajout seul, une consigne retirée.
        FicheUsagerDEssai.peupler(jdbc, etablissement, usager, marque);
        // Lot 15 (074) : un moteur d'IA retenu, effacé avec l'établissement.
        MoteursIaDEssai.peupler(jdbc, etablissement, marque);
        // Lot 10 (075) : accord puis révocation, dans l'historique en ajout seul des consentements par finalité.
        ConsentementsParFinaliteDEssai.peupler(jdbc, etablissement, usager, marque);
        // Lot C1 (076) : demande, historique, orientation répondue et commentée, liste d'attente.
        DemandesDEssai.peupler(jdbc, etablissement, usager, marque);
        // Lot D1 (077) : un plan d'intervention, sa version, son élément et son responsable, en ajout seul.
        PlansDInterventionDEssai.peupler(jdbc, etablissement, usager, marque);
        // Lot E1 (080) : horaire, exception et absence d'un intervenant, effacés avec l'établissement seul.
        HorairesDEssai.peupler(jdbc, etablissement, marque);
        // Lot K1 (081) : une vue de rapport du compte et son filtre, une fiche du dictionnaire et sa correspondance.
        RapportsEtDictionnaireDEssai.peupler(jdbc, etablissement, compte, marque);
        FormulairesEnrichisDEssai.peupler(jdbc, etablissement, usager, marque);
        // Lot D2 (085) : règle, champ d'exercice, addenda et correction de fiche, en ajout seul.
        ConsignationDEssai.peupler(jdbc, etablissement, usager, marque);
        // Lot D4 (100) : un brouillon de note inscrit, figé, et une version de gabarit, en ajout seul.
        NotesProgressivesDEssai.peupler(jdbc, etablissement, usager, marque);
        // Lot E2 (086) : intervention planifiée de l'usager, occurrence, participant, avertissement accepté, et
        // compétence d'un intervenant — celle-ci ne nomme aucun usager.
        PlanificationDEssai.peupler(jdbc, etablissement, usager, marque);
        // Lot A4 (087) : règle, document signé et acte de signature, en ajout seul.
        SignaturesDEssai.peupler(jdbc, etablissement, usager, marque);
        // Lot G (089) : un service rendu, sa tâche, une correction refusée et sa décision, en ajout seul.
        ServicesRendusDEssai.peupler(jdbc, etablissement, usager, marque);
        // Lot E4 (091) : une attribution de cas et sa fin, en ajout seul.
        ChargesDeCasDEssai.peupler(jdbc, etablissement, usager, marque);
        // Lot I (092) : un partenaire en versions, son entente, un compte rattaché, et un mandat de l'usager avec
        // son message et son signalement.
        PartenairesDEssai.peupler(jdbc, etablissement, usager, marque);
        // Lot F (094) : une saisie de terrain appliquée et une en conflit, qui garde son contenu.
        OperationsDeTerrainDEssai.peupler(jdbc, etablissement, usager, marque);
        // Critère 16.19 (132, ADR-0092) : le dossier archivé, sa marque en ajout seul et la proposition qui l'ordonne.
        ArchivesDEssai.peupler(jdbc, etablissement, usager, marque);
        // Addenda 1, Q35 (224, ADR-0182) : un groupe d'échanges, ses messages, accusés, réactions et appels.
        EchangesDEssai.peupler(jdbc, etablissement, marque);
        return usager;
    }

    private void evenementDeSecurite(IdentifiantEtablissement etablissement) {
        UUID evenement = UUID.randomUUID();
        Timestamp maintenant = Timestamp.from(Instant.now());
        jdbc.update("insert into evenement_securite (identifiant, etablissement, titre, prise_de_connaissance, ouvert_par, "
                + "ouvert_a) values (?, ?, 'ESSAI', ?, 'exploitation', ?)", evenement, etablissement.code(), maintenant, maintenant);
        jdbc.update("insert into signalement_evenement_securite (evenement, renseignements_vises, circonstances, survenu_du, periode_approximative, "
                + "personnes, personnes_au_quebec, nombres_approximatifs, signale_par, signale_a) values (?, 'ESSAI', 'ESSAI', ?, false, "
                + "1, 1, false, 'exploitation', ?)", evenement, java.sql.Date.valueOf(LocalDate.now()), maintenant);
    }

    private long lignes(String table, String colonne, Object valeur) {
        return jdbc.queryForObject("select count(*) from " + table + " where " + colonne + " = ?", Long.class, valeur);
    }

    /** Nombre de lignes de l'établissement dans chaque table qui porte la colonne d'établissement. */
    private Map<String, Long> volumes(IdentifiantEtablissement etablissement) {
        Map<String, Long> volumes = new TreeMap<>();
        jdbc.queryForList("select table_name from information_schema.columns where table_schema = current_schema() "
                + "and column_name = 'etablissement'", String.class)
                .forEach(table -> volumes.put(table, lignes(table, "etablissement", etablissement.code())));
        volumes.put("etablissement", lignes("etablissement", "code", etablissement.code()));
        return volumes;
    }

    private String consigner(IdentifiantEtablissement etablissement, String corps) throws Exception {
        String reponse = mvc.perform(exploitation(post("/api/exploitation/etablissements/{code}/destructions",
                        etablissement.code())).content(corps))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return JSON.readTree(reponse).get("identifiant").asString();
    }

    private void cloturer(IdentifiantEtablissement code) {
        Etablissement etablissement = etablissements.parIdentifiant(code).orElseThrow();
        etablissements.enregistrer(etablissement.engagerLaCloture().cloturer());
    }

    /**
     * Un compte de connexion au mot de passe connu, sans second facteur, sous l'identité métier
     * donnée (l'UUID du dossier, pour un usager), et la session HTTP qu'il ouvre par la vraie porte.
     */
    private MockHttpSession sessionOuverte(IdentifiantEtablissement etablissement, String identite, String role)
            throws Exception {
        String connexion = ("session-" + UUID.randomUUID()).toLowerCase();
        jdbc.update("insert into compte_utilisateur (identifiant, identifiant_metier, etablissement, nom_affichage, "
                        + "empreinte_mot_de_passe, actif, echecs_consecutifs, mot_de_passe_a_changer, creee_a) "
                        + "values (?, ?, ?, 'Session', ?, true, 0, false, ?)",
                connexion, identite, etablissement.code(), empreintes.calculer(MOT_DE_PASSE), Timestamp.from(Instant.now()));
        jdbc.update("insert into compte_role (compte, role) values (?, ?)", connexion, role);
        MockHttpSession session = (MockHttpSession) mvc.perform(post("/api/session").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"identifiant":"%s","motDePasse":"%s"}""".formatted(connexion, MOT_DE_PASSE)))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession(false);
        assertThat(statutDeLaSession(session)).as("session ouverte avant la destruction").isEqualTo(200);
        return session;
    }

    private int statutDeLaSession(MockHttpSession session) throws Exception {
        return mvc.perform(get("/api/session").session(session)).andReturn().getResponse().getStatus();
    }

    private static String texteDuPdf(byte[] octets) throws Exception {
        PdfReader lecteur = new PdfReader(octets);
        StringBuilder texte = new StringBuilder();
        for (int page = 1; page <= lecteur.getNumberOfPages(); page++) {
            texte.append(new PdfTextExtractor(lecteur).getTextFromPage(page)).append('\n');
        }
        lecteur.close();
        return texte.toString();
    }

    @Test
    @DisplayName("FONC-S06 — l'usager visé disparaît, tables filles, compte et secrets compris; ni un autre usager ni un voisin")
    void destructionCiblee() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantEtablissement voisin = nouvelEtablissement();
        UUID vise = peupler(ici, "vise-" + ici.code());
        UUID garde = peupler(ici, "garde-" + ici.code());
        peupler(voisin, "voisin-" + voisin.code());
        Map<String, Long> voisinAvant = volumes(voisin);
        String recue = LocalDate.now(ZoneId.of("America/Toronto")).toString();

        String instruction = consigner(ici, """
                {"portee":"USAGER","usager":"%s","donneePar":"Marie Côté, responsable PRP","recueLe":"%s","echeance":"%s"}
                """.formatted(vise, recue, recue));
        mvc.perform(exploitation(post("/api/exploitation/etablissements/{code}/destructions/{id}/execution",
                        ici.code(), instruction)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situation").value("EXECUTEE_DANS_LE_DELAI"))
                .andExpect(jsonPath("$.execution.operations[?(@.table == 'synthese_piste_element')].lignes").value(1))
                .andExpect(jsonPath("$.execution.operations[?(@.table == 'alerte_transition')].lignes").value(1))
                .andExpect(jsonPath("$.execution.operations[?(@.table == 'episode_suivi_transition')].lignes").value(1))
                .andExpect(jsonPath("$.execution.operations[?(@.table == 'synthese_observation')].lignes").value(1))
                .andExpect(jsonPath("$.execution.operations[?(@.table == 'synthese_recommandation')].lignes").value(1))
                .andExpect(jsonPath("$.execution.operations[?(@.table == 'second_facteur')].lignes").value(1))
                .andExpect(jsonPath("$.execution.operations[?(@.table == 'tache_transition')].lignes").value(2))
                .andExpect(jsonPath("$.execution.operations[?(@.table == 'consentement_finalite')].lignes").value(2))
                .andExpect(jsonPath("$.execution.operations[?(@.table == 'plan_intervention_version')].lignes").value(1))
                .andExpect(jsonPath("$.execution.conservations[?(@.table == 'journal_utilisation')]").exists());

        assertThat(lignes("usager", "identifiant", vise)).isZero();
        assertThat(lignes("reponse_questionnaire", "usager_id", vise)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from reponse_questionnaire_ligne where valeur = ?", Long.class,
                "reponse-vise-" + ici.code())).isZero();
        assertThat(jdbc.queryForObject("select count(*) from synthese_piste_element where element = ?", Long.class,
                "element-vise-" + ici.code())).isZero();
        assertThat(lignes("compte_utilisateur", "identifiant", "compte-vise-" + ici.code())).isZero();
        assertThat(lignes("second_facteur", "compte", "compte-vise-" + ici.code())).isZero();
        assertThat(lignes("compte_role", "compte", "compte-vise-" + ici.code())).isZero();
        assertThat(lignes("journal_utilisation", "usager_id", vise)).as("journal scellé conservé").isOne();
        assertThat(lignes("tache_transition", "usager_id", vise)).isZero();
        assertThat(lignes("rattachement_usager", "usager_id", vise)).as("rattachement de l'usager détruit").isZero();
        assertThat(lignes("usager_programme", "usager_id", vise)).isZero();
        assertThat(lignes("rattachement_usager", "usager_id", garde)).as("celui d'un autre usager reste").isOne();
        assertThat(lignes("usager_programme", "usager_id", garde)).isOne();
        assertThat(lignes("consentement_finalite", "usager_id", vise)).as("consentements de l'usager détruits").isZero();
        assertThat(lignes("consentement_finalite", "usager_id", garde)).as("ceux d'un autre usager restent").isEqualTo(2);
        assertThat(lignes("territoire", "etablissement", ici.code()))
                .as("la structure n'est pas une donnée de l'usager").isEqualTo(2);
        for (String table : java.util.List.of("fiche_usager", "fiche_usager_adresse", "fiche_usager_personne_ressource",
                "fiche_usager_identifiant_source", "fiche_usager_version", "fiche_usager_changement",
                "consigne_securite", "milieu_de_vie", "heures_autorisees", "administration_de_medicament",
                "observation_de_la_medication", "evaluation_rsipa")) {
            assertThat(lignes(table, "usager_id", vise)).as("fiche SAD détruite, verrous en ajout seul compris : " + table)
                    .isZero();
            assertThat(lignes(table, "usager_id", garde)).as("celle d'un autre usager reste : " + table).isOne();
        }
        for (String table : java.util.List.of("demande_service", "demande_evenement", "demande_orientation",
                "demande_orientation_commentaire", "liste_attente_inscription", "liste_attente_priorite")) {
            assertThat(lignes(table, "usager_id", vise)).as("demandes détruites, verrous en ajout seul compris : " + table)
                    .isZero();
            assertThat(lignes(table, "usager_id", garde)).as("celles d'un autre usager restent : " + table).isOne();
        }
        // Lot K1 (081) : la vue suit le compte détruit, filtre compris; celle d'un autre compte reste, et le
        // dictionnaire, qui ne nomme personne, n'est pas touché.
        assertThat(lignes("vue_de_rapport", "proprietaire", "compte-vise-" + ici.code())).isZero();
        assertThat(lignes("vue_de_rapport", "proprietaire", "compte-garde-" + ici.code())).isOne();
        assertThat(lignes("vue_de_rapport_filtre", "etablissement", ici.code())).isOne();
        assertThat(lignes("dictionnaire_entree", "etablissement", ici.code())).isEqualTo(2);
        assertThat(lignes("dictionnaire_correspondance", "etablissement", ici.code())).isEqualTo(2);
        assertThat(lignes("cible_indicateur", "etablissement", ici.code()))
                .as("une cible ne nomme aucun usager : la destruction ciblée la laisse").isEqualTo(2);
        assertThat(lignes("format_import_rsipa", "etablissement", ici.code()))
                .as("un format d'import ne nomme aucun usager : la destruction ciblée le laisse").isEqualTo(2);
        for (String table : java.util.List.of("plan_intervention", "plan_intervention_version",
                "plan_intervention_element", "plan_intervention_responsable")) {
            assertThat(lignes(table, "usager_id", vise)).as("plan détruit, verrous en ajout seul compris : " + table)
                    .isZero();
            assertThat(lignes(table, "usager_id", garde)).as("celui d'un autre usager reste : " + table).isOne();
        }
        for (String table : java.util.List.of("horaire_type", "horaire_type_quart", "horaire_type_pause",
                "horaire_type_secteur", "horaire_exception", "horaire_exception_plage", "absence_intervenant")) {
            assertThat(lignes(table, "etablissement", ici.code()))
                    .as("l'horaire d'un intervenant ne nomme aucun usager : la destruction ciblée le laisse : " + table)
                    .isPositive();
        }
        // Lot E2 (086) : l'intervention planifiée part avec son usager, assignations et avertissements acceptés
        // compris, malgré leurs verrous en ajout seul; la compétence d'un intervenant ne nomme personne et reste.
        for (String table : java.util.List.of("intervention_planifiee", "intervention_competence_requise",
                "occurrence_intervention", "participant_occurrence", "avertissement_accepte")) {
            assertThat(lignes(table, "usager_id", vise)).as("planification détruite, verrous compris : " + table)
                    .isZero();
            assertThat(lignes(table, "usager_id", garde)).as("celle d'un autre usager reste : " + table).isOne();
        }
        // Lot G (089) : le service rendu part avec son usager, versions, tâches et décisions comprises; ADR-0103
        // (143) : la preuve de sa confirmation aussi.
        for (String table : java.util.List.of("service_rendu", "service_rendu_version", "service_rendu_tache",
                "decision_correction_service", "preuve_de_confirmation")) {
            assertThat(lignes(table, "usager_id", vise)).as("service rendu détruit, verrous compris : " + table)
                    .isZero();
            assertThat(lignes(table, "usager_id", garde)).as("celui d'un autre usager reste : " + table).isPositive();
        }
        // Lot F (094) : les saisies de terrain partent avec leur usager, contenu des conflits compris.
        assertThat(lignes("operation_de_terrain", "usager_id", vise)).as("saisies de terrain détruites").isZero();
        assertThat(lignes("operation_de_terrain", "usager_id", garde)).as("celles d'un autre usager restent")
                .isEqualTo(2);
        // Critère 6.9 (125) : la décision de réconciliation part avec la saisie qu'elle tranche, verrou compris.
        assertThat(lignes("reconciliation_de_terrain", "usager_id", vise)).as("réconciliations détruites").isZero();
        assertThat(lignes("reconciliation_de_terrain", "usager_id", garde)).as("celle d'un autre usager reste")
                .isOne();
        // Lot E4 (091) : l'attribution de cas part avec son usager, sa fin comprise.
        for (String table : java.util.List.of("attribution_de_cas", "fin_attribution_de_cas")) {
            assertThat(lignes(table, "usager_id", vise)).as("attribution détruite, verrous compris : " + table)
                    .isZero();
            assertThat(lignes(table, "usager_id", garde)).as("celle d'un autre usager reste : " + table).isOne();
        }
        // Lot I (092) : mandat, message et signalement partent avec l'usager, verrous compris; le répertoire, qui
        // ne nomme aucun usager, reste.
        for (String table : java.util.List.of("mandat_partenaire", "mandat_message", "mandat_signalement",
                "partage_piece_partenaire", "retrait_partage_piece", "service_declare_partenaire",
                "decision_service_declare", "piece_deposee_partenaire", "decision_piece_deposee",
                // Addenda 1, Q18 (222, ADR-0178) : partenaires nommés au plan, accès, lectures et retraits.
                "partenaire_au_plan", "retrait_partenaire_au_plan", "acces_partenaire_au_plan",
                "retrait_acces_partenaire_au_plan", "consultation_plan_partenaire")) {
            assertThat(lignes(table, "usager_id", vise)).as("mandat détruit, verrous compris : " + table).isZero();
            assertThat(lignes(table, "usager_id", garde)).as("celui d'un autre usager reste : " + table).isOne();
        }
        // Critère 16.19 (132, ADR-0092) : la marque d'archive part avec l'usager, verrou compris; la proposition qui
        // l'a ordonnée, preuve de la décision, reste.
        assertThat(lignes("element_archive", "usager_id", vise)).as("marque d'archive détruite").isZero();
        assertThat(lignes("element_archive", "usager_id", garde)).as("celle d'un autre usager reste").isOne();
        assertThat(lignes("proposition_d_epuration", "etablissement", ici.code())).as("les propositions restent")
                .isEqualTo(2);
        assertThat(lignes("partenaire", "etablissement", ici.code())).as("le répertoire ne nomme aucun usager")
                .isEqualTo(2);
        assertThat(lignes("competence_intervenant", "etablissement", ici.code()))
                .as("la compétence d'un intervenant ne nomme aucun usager").isEqualTo(2);
        // Lot A4 (087) : les signatures de l'usager partent avec lui, verrous compris; la règle, qui ne nomme
        // personne, reste.
        for (String table : java.util.List.of("document_signe", "acte_de_signature", "sceau_de_signature",
                "signature_personnelle", "preuve_de_signature_personnelle")) {
            assertThat(lignes(table, "usager_id", vise)).as("signature détruite : " + table).isZero();
            assertThat(lignes(table, "usager_id", garde)).as("celle d'un autre usager reste : " + table).isOne();
        }
        assertThat(lignes("regle_de_signature", "etablissement", ici.code())).as("les règles restent").isEqualTo(2);
        // Lot E3 (090) : retraits, suspensions, reprises, occurrences touchées, transfert du suivi et son rapport
        // partent avec l'usager qu'ils nomment, malgré leurs verrous en ajout seul.
        for (String table : java.util.List.of("retrait_participant", "suspension_de_services", "reprise_de_services",
                "occurrence_suspendue", "transfert_de_charge", "element_transfere")) {
            assertThat(lignes(table, "usager_id", vise)).as("continuité détruite, verrous compris : " + table).isZero();
            assertThat(lignes(table, "usager_id", garde)).as("celle d'un autre usager reste : " + table).isOne();
        }
        // Lot A3 (079) : la saisie close, verrouillée par déclencheur, part avec son usager.
        assertThat(lignes("formulaire_saisie", "usager_id", vise)).as("saisie de l'usager détruite").isZero();
        assertThat(lignes("formulaire_saisie", "usager_id", garde)).as("celle d'un autre usager reste").isOne();
        // Lot D2 (085) : addenda et correction de fiche, verrouillés par déclencheur, partent avec leur usager;
        // les règles et les champs d'exercice ne nomment aucun usager et restent.
        for (String table : java.util.List.of("note_intervention_addenda", "fiche_correction")) {
            assertThat(lignes(table, "usager_id", vise)).as("complément de l'usager détruit : " + table).isZero();
            assertThat(lignes(table, "usager_id", garde)).as("celui d'un autre usager reste : " + table).isOne();
        }
        assertThat(lignes("regle_de_consignation", "etablissement", ici.code())).isEqualTo(2);
        // Lot D4 (100) : le brouillon clos, verrouillé par déclencheur, part avec son usager; le gabarit, qui ne
        // nomme aucun usager, reste.
        assertThat(lignes("note_brouillon", "usager_id", vise)).as("brouillon de l'usager détruit").isZero();
        assertThat(lignes("note_brouillon", "usager_id", garde)).as("celui d'un autre usager reste").isOne();
        assertThat(lignes("gabarit_de_note", "etablissement", ici.code())).isEqualTo(2);
        assertThat(lignes("champ_d_exercice_mouvement", "etablissement", ici.code())).isEqualTo(2);
        // Lot D3 (099) : les ciblages des types de plan ne nomment aucun usager et restent.
        assertThat(lignes("type_de_plan_ciblage", "etablissement", ici.code())).isEqualTo(2);
        assertThat(lignes("type_de_plan_ciblage_code", "etablissement", ici.code())).isEqualTo(2);
        assertThat(lignes("tache_transition", "usager_id", garde)).as("l'historique d'un autre usager reste").isEqualTo(2);
        assertThat(lignes("usager", "identifiant", garde)).isOne();
        assertThat(jdbc.queryForObject("select count(*) from synthese_piste_element where element = ?", Long.class,
                "element-garde-" + ici.code())).isOne();
        assertThat(volumes(voisin)).isEqualTo(voisinAvant);

        mvc.perform(administration(get("/api/destructions"), ici))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].identifiant").value(instruction))
                .andExpect(jsonPath("$[0].execution.executeePar").value("exploitation"));
        mvc.perform(administration(get("/api/destructions"), voisin)).andExpect(jsonPath("$.length()").value(0));
        byte[] compteRendu = mvc.perform(administration(get("/api/destructions/{id}/attestation", instruction), ici))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(texteDuPdf(compteRendu)).contains("Compte rendu de destruction", vise.toString(), "synthese_piste_element");
        mvc.perform(administration(get("/api/destructions/{id}/attestation", instruction), voisin))
                .andExpect(status().isNotFound());
        mvc.perform(exploitation(post("/api/exploitation/etablissements/{code}/destructions/{id}/execution",
                ici.code(), instruction))).andExpect(status().isUnprocessableEntity());
    }

    @Test
    @DisplayName("FONC-S07 — au terme du contrat, tout l'établissement clôturé disparaît, journal et registre compris; le voisin reste entier")
    void destructionDeFinDeContrat() throws Exception {
        IdentifiantEtablissement fin = nouvelEtablissement();
        IdentifiantEtablissement voisin = nouvelEtablissement();
        peupler(fin, "fin-" + fin.code());
        evenementDeSecurite(fin);
        peupler(voisin, "voisin-" + voisin.code());
        evenementDeSecurite(voisin);
        // DYN-08 : la consultation sème la version 1 du cycle des tâches, protégée en ajout seul (048, 052).
        for (IdentifiantEtablissement etablissement : List.of(fin, voisin)) {
            mvc.perform(administration(get("/api/administration/cycles-de-vie/tache"), etablissement))
                    .andExpect(status().isOk());
            // FONC-T05 : la lecture des rôles les sème, et publie leur version 1, protégée en ajout seul (057).
            mvc.perform(administration(get("/api/administration/roles"), etablissement)).andExpect(status().isOk());
            // Critère 18.8 (123) : une incompatibilité de permissions, configuration de l'établissement effacée avec lui.
            jdbc.update("insert into incompatibilite_permissions (identifiant, etablissement, premiere, seconde, motif, "
                    + "declaree_par, declaree_le) values (?, ?, 'identite.roles.administrer', 'rapports.donnees.extraire', "
                    + "'essai', 'essai', now())", UUID.randomUUID(), etablissement.code());
            // Critère 1.2 (127) : un libellé de l'interface surchargé, configuration de l'établissement effacée avec lui.
            jdbc.update("insert into surcharge_de_libelle (identifiant, etablissement, cle, langue, valeur, auteur, "
                    + "saisie_a) values (?, ?, 'navigation.administration.libelle', 'fr', 'Gestion', 'essai', now())",
                    UUID.randomUUID(), etablissement.code());
            // Critère 9.1 (146) : un format de facture, son essai et sa mise en vigueur, effacés avec l'établissement.
            FormatsDeFactureDEssai.peupler(jdbc, etablissement, "destruction");
            // Critères 8.4 et 19.2 (137) : un client de l'API externe et sa révocation, effacés avec l'établissement.
            UUID client = UUID.randomUUID();
            jdbc.update("insert into client_externe (identifiant, etablissement, identifiant_de_client, compte, scopes, "
                    + "liaison_au_certificat, enregistre_par, enregistre_le) values (?, ?, ?, 'svc', "
                    + "'telesoin.demandes.lire', false, 'essai', now())", client, etablissement.code(), "client-" + client);
            jdbc.update("insert into revocation_client_externe (client_id, etablissement, revoque_par, revoque_le, motif) "
                    + "values (?, ?, 'essai', now(), 'essai')", client, etablissement.code());
        }
        // DYN-05 : l'établissement qui finit vit à l'heure de Kiritimati (UTC+14), un jour d'avance sur Toronto.
        ZoneId kiritimati = ZoneId.of("Pacific/Kiritimati");
        jdbc.update("insert into parametre_etablissement (etablissement, module_cle, cle, saisie_a, valeur, effectif_du, "
                + "auteur) values (?, 'plateforme', 'fuseauHoraire', ?, ?, ?, 'essai')", fin.code(),
                Timestamp.from(Instant.now()), kiritimati.getId(), java.sql.Date.valueOf(LocalDate.of(2020, 1, 1)));
        Map<String, Long> voisinAvant = volumes(voisin);
        assertThat(voisinAvant.get("cycle_de_vie_version")).isEqualTo(1L);
        assertThat(voisinAvant.get("role_version")).isPositive();
        assertThat(volumes(fin).get("role_version")).isPositive();
        assertThat(volumes(fin).get("incompatibilite_permissions")).isOne();
        assertThat(volumes(fin).get("surcharge_de_libelle")).isOne();
        assertThat(List.of(volumes(fin).get("format_de_facture"), volumes(fin).get("essai_de_format_de_facture"),
                volumes(fin).get("mise_en_vigueur_de_format"))).containsOnly(1L);
        assertThat(volumes(fin).get("client_externe")).isOne();
        assertThat(volumes(fin).get("revocation_client_externe")).isOne();
        String corps = """
                {"portee":"ETABLISSEMENT","donneePar":"Jean Roy, directeur des ressources informationnelles","recueLe":"%s","finDuContrat":"%s"}
                """.formatted(LocalDate.now(ZoneId.of("America/Toronto")), LocalDate.now(ZoneId.of("America/Toronto")).minusDays(5));

        mvc.perform(exploitation(post("/api/exploitation/etablissements/{code}/destructions", fin.code())).content(corps))
                .andExpect(status().isUnprocessableEntity());
        cloturer(fin);
        String instruction = consigner(fin, corps);
        mvc.perform(exploitation(post("/api/exploitation/etablissements/{code}/destructions/{id}/execution",
                        fin.code(), instruction)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.execution.operations[?(@.table == 'journal_utilisation')]").exists())
                .andExpect(jsonPath("$.execution.operations[?(@.table == 'signalement_evenement_securite')].lignes").value(1))
                .andExpect(jsonPath("$.execution.operations[?(@.table == 'alerte_transition')].lignes").value(1))
                .andExpect(jsonPath("$.execution.operations[?(@.table == 'episode_suivi_transition')].lignes").value(1))
                .andExpect(jsonPath("$.execution.operations[?(@.table == 'synthese_recommandation')].lignes").value(1))
                .andExpect(jsonPath("$.execution.operations[?(@.table == 'tache_transition')].lignes").value(2))
                .andExpect(jsonPath("$.execution.operations[?(@.table == 'consentement_finalite')].lignes").value(2))
                .andExpect(jsonPath("$.execution.operations[?(@.table == 'plan_intervention_element')].lignes").value(1));

        volumes(fin).forEach((table, nombre) -> {
            if (!CONSERVEES_A_LA_FIN.contains(table)) {
                assertThat(nombre).as(table).isZero();
            }
        });
        assertThat(jdbc.queryForObject("select count(*) from second_facteur where secret = ?", Long.class,
                "secret-totp-fin-" + fin.code())).isZero();
        assertThat(jdbc.queryForObject("select count(*) from synthese_piste_element where element = ?", Long.class,
                "element-fin-" + fin.code())).isZero();
        assertThat(volumes(voisin)).isEqualTo(voisinAvant);
        assertThat(jdbc.queryForObject("select count(*) from cycle_de_vie_etat e join cycle_de_vie_version v "
                + "on v.id = e.version_id where v.etablissement = ?", Long.class, voisin.code())).isEqualTo(4L);
        assertThat(jdbc.queryForObject("select count(*) from journal_effacement_table where instruction = ?::uuid "
                + "and sort = 'EFFACEE' and restantes = 0", Long.class, instruction)).isGreaterThan(60);
        Instant executeeA = jdbc.queryForObject("select fin from journal_effacement where instruction = ?::uuid",
                Timestamp.class, instruction).toLocalDateTime().toInstant(java.time.ZoneOffset.UTC);
        assertThat(jdbc.queryForObject("select conserver_jusqu_au from journal_effacement where instruction = ?::uuid",
                LocalDate.class, instruction)).as("trois ans comptés du jour de Kiritimati")
                .isEqualTo(LocalDate.ofInstant(executeeA, kiritimati).plusYears(3));
        assertThat(jdbc.queryForObject("select fuseau from journal_effacement where instruction = ?::uuid",
                String.class, instruction)).isEqualTo("Pacific/Kiritimati");
        assertThat(lignes("parametre_etablissement", "etablissement", fin.code()))
                .as("le fuseau fixé est effacé avec le reste : le journal seul s'en souvient").isZero();

        byte[] attestation = mvc.perform(exploitation(get("/api/exploitation/etablissements/{code}/destructions/{id}/attestation",
                        fin.code(), instruction)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(texteDuPdf(attestation)).contains("annexe 10.23.06 C", "NON effectué", "Sauvegardes",
                "journal_utilisation", "Signature", "Fin : " + java.time.format.DateTimeFormatter
                        .ofPattern("yyyy-MM-dd HH:mm:ss").format(executeeA.atZone(kiritimati)));
        mvc.perform(exploitation(post("/api/exploitation/etablissements/{code}/destructions", fin.code())).content(corps))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(exploitation(get("/api/exploitation/destructions")))
                .andExpect(jsonPath("$[?(@.identifiant == '%s')].situation".formatted(instruction))
                        .value("EXECUTEE_DANS_LE_DELAI"));
    }

    @Test
    @DisplayName("FONC-S06 — la session ouverte de l'usager détruit est refusée à la requête suivante; ni celle d'un autre usager, ni celle d'un voisin")
    void sessionsDeLUsagerDetruit() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantEtablissement voisin = nouvelEtablissement();
        UUID vise = peupler(ici, "sv-" + ici.code());
        UUID garde = peupler(ici, "sg-" + ici.code());
        MockHttpSession deLUsagerVise = sessionOuverte(ici, vise.toString(), "ROLE_TS_USAGER");
        MockHttpSession dUnAutreUsager = sessionOuverte(ici, garde.toString(), "ROLE_TS_USAGER");
        MockHttpSession dUnIntervenant = sessionOuverte(ici, "inf." + ici.code(), "ROLE_TS_INTERVENANT");
        MockHttpSession dUnVoisin = sessionOuverte(voisin, vise.toString(), "ROLE_TS_USAGER");
        String recue = LocalDate.now(ZoneId.of("America/Toronto")).toString();
        String instruction = consigner(ici, """
                {"portee":"USAGER","usager":"%s","donneePar":"Marie Côté","recueLe":"%s","echeance":"%s"}
                """.formatted(vise, recue, recue));

        mvc.perform(exploitation(post("/api/exploitation/etablissements/{code}/destructions/{id}/execution",
                ici.code(), instruction))).andExpect(status().isOk());

        assertThat(statutDeLaSession(deLUsagerVise)).as("sans attendre l'expiration").isEqualTo(401);
        assertThat(deLUsagerVise.isInvalid()).as("la session du serveur est invalidée").isTrue();
        assertThat(statutDeLaSession(dUnAutreUsager)).isEqualTo(200);
        assertThat(statutDeLaSession(dUnIntervenant)).isEqualTo(200);
        assertThat(statutDeLaSession(dUnVoisin)).as("même identité, autre établissement : un autre compte").isEqualTo(200);
        assertThat(jdbc.queryForObject("select sessions from journal_effacement where instruction = ?::uuid",
                String.class, instruction)).isEqualTo("REFUSEES");
        byte[] compteRendu = mvc.perform(administration(get("/api/destructions/{id}/attestation", instruction), ici))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        assertThat(texteDuPdf(compteRendu).replaceAll("\\s+", " "))
                .contains("refusées dès leur requête suivante", "Effacement cryptographique (ADR-0015) : NON effectué");
    }

    @Test
    @DisplayName("FONC-S07 — au terme du contrat, toute session ouverte de l'établissement détruit est refusée; celle du voisin non")
    void sessionsDeLEtablissementDetruit() throws Exception {
        IdentifiantEtablissement fin = nouvelEtablissement();
        IdentifiantEtablissement voisin = nouvelEtablissement();
        UUID usager = peupler(fin, "sf-" + fin.code());
        MockHttpSession dUnAdministrateur = sessionOuverte(fin, "admin." + fin.code(), "ROLE_TS_ADMINISTRATION");
        MockHttpSession deLUsager = sessionOuverte(fin, usager.toString(), "ROLE_TS_USAGER");
        MockHttpSession dUnVoisin = sessionOuverte(voisin, "admin." + voisin.code(), "ROLE_TS_ADMINISTRATION");
        cloturer(fin);
        String instruction = consigner(fin, """
                {"portee":"ETABLISSEMENT","donneePar":"Jean Roy","recueLe":"%s","finDuContrat":"2026-10-31"}
                """.formatted(LocalDate.now(ZoneId.of("America/Toronto"))));

        mvc.perform(exploitation(post("/api/exploitation/etablissements/{code}/destructions/{id}/execution",
                fin.code(), instruction))).andExpect(status().isOk());

        assertThat(statutDeLaSession(dUnAdministrateur)).isEqualTo(401);
        assertThat(statutDeLaSession(deLUsager)).isEqualTo(401);
        assertThat(statutDeLaSession(dUnVoisin)).isEqualTo(200);
        assertThat(jdbc.queryForObject("select sessions from journal_effacement where instruction = ?::uuid",
                String.class, instruction)).isEqualTo("REFUSEES");
    }

    @Test
    @DisplayName("les verrous en ajout seul tiennent hors d'une destruction de fin de contrat en cours, pour la bonne instruction")
    void verrousIntacts() throws Exception {
        IdentifiantEtablissement actif = nouvelEtablissement();
        IdentifiantEtablissement clos = nouvelEtablissement();
        peupler(actif, "actif-" + actif.code());
        peupler(clos, "clos-" + clos.code());
        cloturer(clos);
        String instruction = consigner(clos, """
                {"portee":"ETABLISSEMENT","donneePar":"Jean Roy","recueLe":"%s","finDuContrat":"2026-10-31"}
                """.formatted(LocalDate.now(ZoneId.of("America/Toronto"))));
        TransactionTemplate transaction = new TransactionTemplate(transactions);
        long journalAvant = lignes("journal_utilisation", "etablissement", clos.code());

        assertThatThrownBy(() -> jdbc.update("delete from journal_utilisation where etablissement = ?", clos.code()))
                .hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> transaction.executeWithoutResult(etat -> {
            jdbc.queryForObject("select set_config('telesoin.destruction_en_cours', ?, true)", String.class, instruction);
            jdbc.update("delete from journal_utilisation where etablissement = ?", actif.code());
        })).as("l'instruction d'un autre établissement n'ouvre rien").hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> transaction.executeWithoutResult(etat -> {
            jdbc.queryForObject("select set_config('telesoin.destruction_en_cours', ?, true)", String.class, instruction);
            jdbc.update("update journal_utilisation set auteur = 'x' where etablissement = ?", clos.code());
        })).as("une modification n'est jamais admise").hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> transaction.executeWithoutResult(etat -> {
            jdbc.queryForObject("select set_config('telesoin.destruction_en_cours', 'pas-un-identifiant', true)", String.class);
            jdbc.update("delete from journal_utilisation where etablissement = ?", clos.code());
        })).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("delete from instruction_destruction where identifiant = ?::uuid", instruction))
                .hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("update instruction_destruction set donnee_par = 'x' where identifiant = ?::uuid",
                instruction)).hasMessageContaining("ajout seul");
        assertThat(lignes("journal_utilisation", "etablissement", clos.code())).isEqualTo(journalAvant);
    }

    @Test
    @DisplayName("ADR-0091 — la destruction de l'usager emporte ses pièces restantes et garde la preuve des pièces déjà effacées")
    void preuveDesPiecesEffaceesConservee() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID vise = peupler(ici, "pieces-" + ici.code());
        UUID categorie = UUID.randomUUID();
        jdbc.update("insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif) "
                + "values (?, ?, 'categorie-de-piece-jointe', 'PHOTO_ESSAI', null, 99, true)", categorie, ici.code());
        UUID restante = UUID.randomUUID();
        jdbc.update("insert into piece_jointe (identifiant, etablissement, usager_id, categorie_valeur_id, titre, "
                + "nom_du_fichier, format, taille, empreinte, deposee_par, deposee_le) values (?, ?, ?, ?, 'Photo', "
                + "'photo.png', 'PNG', 10, ?, 'essai', ?)", restante, ici.code(), vise, categorie, "a".repeat(64),
                Timestamp.from(Instant.now()));
        UUID effacee = UUID.randomUUID();
        UUID ancienne = UUID.randomUUID();
        jdbc.update("insert into instruction_destruction (identifiant, etablissement, portee, usager, donnee_par, "
                + "recue_le, echeance, consignee_par, consignee_a) values (?, ?, 'PIECES_JOINTES', ?, 'Épuration', ?, ?, "
                + "'admin.b', ?)", ancienne, ici.code(), vise, java.sql.Date.valueOf(LocalDate.now()),
                java.sql.Date.valueOf(LocalDate.now()), Timestamp.from(Instant.now()));
        jdbc.update("insert into piece_visee_par_destruction (instruction, piece_id, etablissement, usager) "
                + "values (?, ?, ?, ?)", ancienne, effacee, ici.code(), vise);
        String recue = LocalDate.now(ZoneId.of("America/Toronto")).toString();

        String instruction = consigner(ici, """
                {"portee":"USAGER","usager":"%s","donneePar":"Marie Côté, responsable PRP","recueLe":"%s","echeance":"%s"}
                """.formatted(vise, recue, recue));
        mvc.perform(exploitation(post("/api/exploitation/etablissements/{code}/destructions/{id}/execution",
                        ici.code(), instruction)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.execution.operations[?(@.table == 'piece_jointe')].lignes").value(1))
                .andExpect(jsonPath("$.execution.conservations[?(@.table == 'piece_visee_par_destruction')]").exists());

        assertThat(lignes("piece_jointe", "usager_id", vise)).isZero();
        assertThat(lignes("piece_visee_par_destruction", "usager", vise)).as("preuve conservée").isOne();
        assertThatThrownBy(() -> jdbc.update("delete from piece_visee_par_destruction where instruction = ?", ancienne))
                .hasMessageContaining("ajout seul");
    }

    @Test
    @DisplayName("les tables protégées par déclencheur sont exactement celles dont la destruction a décidé le sort")
    void tablesProtegeesConnues() {
        Set<String> protegees = new TreeSet<>(jdbc.queryForList("select distinct cl.relname from pg_trigger t "
                + "join pg_class cl on cl.oid = t.tgrelid join pg_namespace n on n.oid = cl.relnamespace "
                + "where not t.tgisinternal and n.nspname = current_schema()", String.class));

        assertThat(protegees).as("une nouvelle table protégée : décider son sort à la destruction (051)")
                .containsExactlyInAnyOrder("journal_utilisation", "evenement_securite", "signalement_evenement_securite",
                        "inscription_evenement_securite", "rapport_evenement_securite", "detection_securite",
                        "qualification_detection_securite", "instruction_destruction", "journal_effacement",
                        "journal_effacement_table", "cycle_de_vie_version", "cycle_de_vie_etat",
                        "cycle_de_vie_transition", "role_version", "attribution_role_mouvement",
                        "reglage_module_version", "alerte_transition", "episode_suivi_transition",
                        "synthese_observation", "synthese_piste", "synthese_piste_element",
                        "synthese_recommandation", "tache_transition",
                        // Lot B1 (073) : historique de la fiche et consignes, effacés avec l'usager ou l'établissement.
                        "fiche_usager_version", "fiche_usager_changement", "consigne_securite",
                        // Addenda 1, Q15 (210, ADR-0172) : milieux de vie déclarés, effacés avec l'usager ou
                        // l'établissement.
                        "milieu_de_vie",
                        // Addenda 1, Q27 (214, ADR-0174) : heures autorisées en allocation directe, effacées avec
                        // l'usager ou l'établissement.
                        "heures_autorisees",
                        // Addenda 1, Q40 (218, ADR-0176) : administrations et suivi de la médication, effacés avec
                        // l'usager ou l'établissement.
                        "administration_de_medicament", "observation_de_la_medication",
                        // Addenda 1, Q13 (220, ADR-0177) : évaluations du RSIPA versées, effacées avec l'usager ou
                        // l'établissement; versions du format d'import, avec l'établissement seul.
                        "evaluation_rsipa", "format_import_rsipa",
                        // Lot 10 (075) : consentements par finalité, en ajout seul.
                        "consentement_finalite",
                        // Lot C1 (076) : historiques des demandes et orientations, effacés avec l'usager ou l'établissement.
                        "demande_evenement", "demande_orientation", "demande_orientation_commentaire",
                        "liste_attente_priorite",

                        // Lot D1 (077) : plans d'intervention et leurs versions, en ajout seul.
                        "plan_intervention", "plan_intervention_version", "plan_intervention_element",
                        "plan_intervention_responsable",
                        // Lot TI 9 (082) : registres de la conservation, effacés avec l'établissement seulement.
                        "regle_de_conservation", "gel_de_conservation", "levee_de_gel", "proposition_d_epuration",
                        "element_d_epuration", "decision_d_epuration", "rapport_d_epuration", "resultat_d_epuration",
                        "ancre_du_journal",
                        // Lot E1 (080) : horaires en ajout seul, absences et exceptions annulées une fois; effacés
                        // avec l'établissement seul — aucune ligne n'y nomme un usager.
                        "horaire_type", "horaire_type_quart", "horaire_type_pause", "horaire_type_secteur",
                        "horaire_exception", "horaire_exception_plage", "absence_intervenant",
                        // Addenda 1, Q33 (216, ADR-0175) : cibles de Santé Québec, effacées avec l'établissement
                        // seul — aucune ne nomme un usager.
                        "cible_indicateur",
                        // Lot A3 (079) : retraits de versions en ajout seul, saisies closes figées.
                        "questionnaire_retrait", "formulaire_saisie",
                        // Lot TI 12 (083) : accès de soutien, décisions et actes, effacés avec l'établissement seulement.
                        "acces_de_soutien", "acces_de_soutien_portee", "decision_sur_acces_de_soutien",
                        "acte_sous_acces_de_soutien",
                        // Lot TI 16 (084) : notes de version publiées, figées; communes à la plateforme, la
                        // destruction les conserve (portée commune) et n'a rien à y effacer.
                        "note_de_version", "note_de_version_element",
                        // US-586 (231, ADR-0187) : fenêtres de travaux, figées; communes à la plateforme, la
                        // destruction les laisse (hors des données); portée et avis, sans déclencheur, sont effacés.
                        "fenetre_de_travaux",
                        // Lot D2 (085) : règles de consignation et champs d'exercice, effacés avec l'établissement
                        // seul; addenda et corrections de fiches, effacés aussi avec l'usager.
                        "regle_de_consignation", "regle_de_consignation_champ", "champ_d_exercice_mouvement",
                        "note_intervention_addenda", "fiche_correction",
                        // Lot E2 (086) : intervention figée, assignations et avertissements acceptés en ajout seul;
                        // effacés avec l'établissement, ou avec l'usager qu'ils nomment.
                        "intervention_planifiee", "intervention_competence_requise", "participant_occurrence",
                        "avertissement_accepte",
                        // US-585, suite (241, ADR-0184) : déplacements et conflits qu'ils acceptent, en ajout seul;
                        // effacés avec l'établissement, ou avec l'usager qu'ils nomment.
                        "deplacement_occurrence", "conflit_accepte_au_deplacement",
                        // Lot A4 (087) : règles et actes de signature; les signatures partent avec l'usager ou
                        // l'établissement, les règles avec l'établissement seulement.
                        "regle_de_signature", "document_signe", "acte_de_signature",
                        // ADR-0093 (134) : sceaux électroniques des actes, partis avec l'usager ou l'établissement.
                        "sceau_de_signature",
                        // Addenda 1, Q25 (212, ADR-0173) : circuits des règles, effacés avec l'établissement seul, et
                        // circuits figés des documents, effacés aussi avec l'usager.
                        "etape_de_regle_de_signature", "etape_de_document_signe",
                        // Lot G (089) : services rendus, leurs versions, tâches et décisions, en ajout seul.
                        "service_rendu", "service_rendu_version", "service_rendu_tache", "decision_correction_service",
                        // ADR-0103 (143) : preuves des confirmations, parties avec l'usager ou l'établissement.
                        "preuve_de_confirmation",
                        // Lot E4 (091) : attributions de cas et leurs fins, en ajout seul.
                        "attribution_de_cas", "fin_attribution_de_cas",
                        // Lot I (092) : répertoire des partenaires en versions, ententes, comptes rattachés, mandats,
                        // messages et signalements; effacés avec l'établissement, ou avec l'usager qu'ils nomment.
                        "partenaire", "partenaire_version", "partenaire_version_territoire",
                        "partenaire_version_service", "partenaire_version_responsable", "entente_partenaire",
                        "entente_partenaire_service", "partenaire_compte", "mandat_partenaire", "mandat_message",
                        "mandat_signalement",
                        // Lot E3 (090) : remplacements, suspensions, reprises et transferts en ajout seul; effacés
                        // avec l'établissement, ou avec l'usager qu'ils nomment.
                        "retrait_participant", "suspension_de_services", "reprise_de_services", "occurrence_suspendue",
                        "transfert_de_charge", "element_transfere",
                        // Lot F (094) : journal des saisies de terrain, en ajout seul.
                        "operation_de_terrain",
                        // Lot D3 (099) : ciblages des types de plan, effacés avec l'établissement seulement.
                        "type_de_plan_ciblage", "type_de_plan_ciblage_code",
                        // Lot D4 (100) : brouillons de notes figés une fois clos, versions de gabarits en ajout seul;
                        // effacés avec l'établissement, ou avec l'usager qu'ils nomment.
                        "note_brouillon", "gabarit_de_note",
                        // US-615 (258) : retraits datés des versions de gabarits, en ajout seul; effacés avec
                        // l'établissement seulement (ils ne nomment aucun usager).
                        "gabarit_de_note_retrait",
                        // Lot I, suite (103) : invitations au portail partenaire et leurs avis, en ajout seul; effacées
                        // avec l'établissement seulement (elles ne nomment aucun usager).
                        "invitation_au_portail", "invitation_au_portail_avis",
                        // Lot TI 3 (104) : registre des clés, en ajout seul sans exception; conservé à la fin du
                        // contrat, il prouve l'effacement cryptographique.
                        "registre_des_cles",
                        // Lot B3 (105) : pièces jointes et leurs retraits, effacés avec l'usager ou l'établissement;
                        // leurs contenus, à l'entrepôt, le sont après (ADR-0061).
                        "piece_jointe", "piece_jointe_retrait",
                        // Lot H (106) : plans de routes et verrous, en ajout seul; effacés avec l'établissement.
                        "version_de_plan_de_routes", "etape_de_route", "retour_de_route", "intervention_non_affectee",
                        "verrou_de_route",
                        // Lot J1 (107) : journal d'interface et changements de situation, en ajout seul; effacés avec
                        // l'établissement, ou — les changements et leurs décisions — avec l'usager qu'ils nomment.
                        "message_d_interface", "traitement_de_message", "changement_de_situation",
                        "decision_sur_changement",
                        // Critère 5.4 (150) : annulations des changements et prises en acte, effacées de même.
                        "annulation_de_changement", "prise_en_acte_d_annulation",
                        // Critère 19.8 (151) : faits reçus d'I-CLSC et décisions, effacés de même.
                        "fait_recu_d_iclsc", "decision_sur_fait_iclsc",
                        // Lot J2 (108) : faits réservés aux lots I-CLSC, en ajout seul; effacés avec l'établissement.
                        "fait_de_lot_iclsc",
                        // Lot J3 (109) : doublons d'usagers et leurs décisions, effacés avec l'établissement ou avec
                        // l'un des deux usagers qu'ils nomment.
                        "doublon_d_usagers", "decision_sur_doublon",
                        // Lot J4 (110) : notes réservées aux messages versés au DCI; effacées avec l'établissement.
                        "note_versee_au_dci",
                        // Lot G2 (111) : tarifs, factures de prestataires, lignes et décisions; pièces comptables,
                        // effacées avec l'établissement seulement.
                        "tarif_d_entente", "facture_de_prestataire", "ligne_de_facture", "decision_sur_facture",
                        // Critère 9.1 (146, ADR-0110) : formats d'import des factures, essais et mises en vigueur, en
                        // ajout seul; effacés avec l'établissement seulement (ils ne nomment aucun usager).
                        "format_de_facture", "essai_de_format_de_facture", "mise_en_vigueur_de_format",
                        // Critère 9.1 (152, US-469) : versions des grilles tarifaires et leurs tarifs, en ajout seul;
                        // effacées avec l'établissement seulement.
                        "grille_tarifaire", "tarif_de_grille",
                        // Lot H2 (113) : avis d'affectation et prises de connaissance; effacés avec l'établissement.
                        "avis_d_affectation", "prise_de_connaissance_d_avis",
                        // Lot H4 (114) : motifs des écarts de route; effacés avec l'établissement.
                        "justification_d_ecart_de_route",
                        // Lot E8 (116) : appels reliés aux occurrences; effacés avec l'établissement.
                        "lien_appel_occurrence",
                        // Critère 16.17 (117) : historiques des rattachements; effacés avec l'établissement.
                        "historique_rattachement_usager", "historique_port_d_attache",
                        // Les rattachements eux-mêmes portent le déclencheur qui les historise; leur effacement
                        // reste permis, et rien n'est historisé pendant une destruction.
                        "rattachement_usager", "port_d_attache",
                        // Lot E9 (118) : consultations reliées aux occurrences; effacées avec l'établissement.
                        "lien_consultation_occurrence",
                        // Lot I3 (119) : disponibilités déclarées par les partenaires; effacées avec l'établissement.
                        "disponibilite_partenaire",
                        // Lot I4 (121) : pièces ouvertes aux partenaires et retraits; effacés avec l'établissement,
                        // ou avec l'usager qu'ils nomment.
                        "partage_piece_partenaire", "retrait_partage_piece",
                        // Addenda 1, Q18 (222, ADR-0178) : partenaires nommés au plan, accès en lecture seule,
                        // lectures au portail et retraits; effacés avec l'établissement, ou avec l'usager qu'ils
                        // nomment.
                        "partenaire_au_plan", "retrait_partenaire_au_plan", "acces_partenaire_au_plan",
                        "retrait_acces_partenaire_au_plan", "consultation_plan_partenaire",
                        // Lot I5 (122) : services déclarés par les partenaires et décisions; effacés avec
                        // l'établissement, ou avec l'usager qu'ils nomment.
                        "service_declare_partenaire", "decision_service_declare",
                        // Critère 8.5 (182, ADR-0135) : rattachement d'un service déclaré à son service rendu, en
                        // ajout seul; effacé avec l'établissement, ou avec l'usager qu'il nomme (usager_id).
                        "service_declare_rattache",
                        // Critère 6.9 (125) : décisions de réconciliation des saisies de terrain; effacées avec
                        // l'établissement, ou avec l'usager qu'elles nomment.
                        "reconciliation_de_terrain",
                        // Critère 1.2 (127) : surcharges des libellés de l'interface, en ajout seul; effacées avec
                        // l'établissement seulement (elles ne nomment aucun usager).
                        "surcharge_de_libelle",
                        // Lot I6 (129) : pièces déposées par les partenaires et décisions; effacées avec
                        // l'établissement, ou avec l'usager qu'elles nomment.
                        "piece_deposee_partenaire", "decision_piece_deposee",
                        // Critère 16.19 (131, ADR-0091) : pièces nommées par une destruction de pièces jointes,
                        // preuve conservée avec l'instruction; éléments effacés nommés au rapport d'épuration,
                        // effacés avec l'établissement seulement.
                        "piece_visee_par_destruction", "element_efface_d_epuration",
                        // Critère 16.19 (132, ADR-0092) : dossiers archivés, effacés avec l'usager ou l'établissement.
                        "element_archive",
                        // Critères 6.5 et 6.7 (136, ADR-0095) : journal des livraisons, effacé avec l'établissement.
                        "livraison_de_notification",
                        // Critères 8.4 et 19.2 (137, ADR-0096) : clients de l'API externe et révocations, en ajout
                        // seul; effacés avec l'établissement seulement (ils ne nomment aucun usager).
                        "client_externe", "revocation_client_externe",
                        // Critère 8.3 (191, ADR-0141) : versions des règles par type de prestataire, en ajout seul;
                        // effacées avec l'établissement seulement (elles ne nomment aucun usager).
                        "regles_type_partenaire",
                        // Critère 16.10 (142, ADR-0101) : versions enveloppées du sel de pseudonymisation, effacées
                        // avec l'établissement (la destruction de la clé maîtresse les rendait déjà illisibles).
                        "sel_de_pseudonymisation",
                        // Devis 14.1 (145, ADR-0105) : demandes de soutien, effacées avec l'établissement.
                        "billet_de_soutien", "evenement_de_billet",
                        // Devis 13.8 (140, ADR-0100) : registre de la plateforme, hors des données d'un établissement.
                        "signal_d_alerte",
                        // Devis 18.13 (155, US-474) : registre d'exploitation des tentatives sur compte inconnu et sa
                        // clé, sans établissement; épurable après 13 mois seulement.
                        "tentative_sur_compte_inconnu", "cle_des_tentatives",
                        // ADR-0126 (167) : preuves des signatures personnelles, parties avec l'usager ou
                        // l'établissement; journal des événements du fournisseur, avec l'établissement.
                        "preuve_de_signature_personnelle", "evenement_de_signature_recu",
                        // Critère 4.2 (193, ADR-0142) : gabarits de plan et activations, configuration effacée avec
                        // l'établissement seulement (ils ne nomment aucun usager).
                        "gabarit_de_plan", "gabarit_de_plan_activation",
                        // Critère 4.2 (194, ADR-0142) : inscriptions en registre des versions de plan, en ajout seul
                        // comme le reste du plan; effacées avec l'usager ou l'établissement.
                        "plan_intervention_inscription",
                        // Critère 6.3 (196, ADR-0144) : tracés reconstitués des plans antérieurs au tracé et journal
                        // de leur reprise, en ajout seul; effacés avec l'établissement (ils ne nomment aucun usager).
                        "trace_reconstituee", "reprise_des_traces",
                        // Addenda 1, Q24 (208, ADR-0171) : attestations des notes signées hors ligne, en ajout seul;
                        // effacées avec l'établissement ou avec l'usager qu'elles nomment.
                        "signature_de_note_hors_ligne",
                        // Addenda 1, Q35 (224, ADR-0182) : fils d'échanges, participations, archivages, messages,
                        // versions, suppressions, pièces, accusés et réactions, en ajout seul; effacés avec
                        // l'établissement seulement (aucune ligne ne nomme un usager).
                        "fil_d_echange", "participation_a_un_fil", "fin_de_participation_a_un_fil",
                        "archivage_de_fil_d_echange", "message_d_echange", "version_de_message_d_echange",
                        "suppression_de_message_d_echange", "piece_d_echange", "accuse_de_message_d_echange",
                        "reaction_a_un_echange");
        List<String> fonctions = jdbc.queryForList("select prosrc from pg_proc where proname in "
                + "('journal_en_ajout_seul', 'registre_securite_en_ajout_seul', 'cycle_de_vie_en_ajout_seul', "
                + "'configuration_versionnee_en_ajout_seul', 'historique_clinique_en_ajout_seul', "
                + "'historique_des_taches_en_ajout_seul', 'historique_de_la_fiche_en_ajout_seul', "
                + "'consigne_retiree_sans_reecriture', 'consentements_par_finalite_en_ajout_seul', "
                + "'historique_des_demandes_en_ajout_seul', 'orientation_repondue_une_fois', "
                + "'plans_d_intervention_en_ajout_seul', 'conservation_en_ajout_seul', "
                + "'horaire_en_ajout_seul', 'annulation_inscrite_une_fois', "
                + "'retraits_de_versions_en_ajout_seul', 'saisie_close_sans_reecriture', "
                + "'soutien_en_ajout_seul', 'consignation_en_ajout_seul', "
                + "'complements_cliniques_en_ajout_seul', "
                + "'planification_en_ajout_seul', 'signatures_en_ajout_seul', "
                + "'services_rendus_en_ajout_seul', 'charges_de_cas_en_ajout_seul', 'partenaires_en_ajout_seul', "
                + "'partenaires_clos_une_fois', 'continuite_en_ajout_seul', 'operations_de_terrain_en_ajout_seul', "
                + "'ciblages_des_types_de_plan_en_ajout_seul', 'brouillon_de_note_clos_fige', "
                + "'invitations_au_portail_en_ajout_seul', 'pieces_jointes_en_ajout_seul', 'routes_en_ajout_seul', "
                + "'interfaces_en_ajout_seul', 'doublons_en_ajout_seul', 'facturation_en_ajout_seul', "
                + "'partages_de_pieces_en_ajout_seul', 'archives_en_ajout_seul', "
                + "'livraisons_en_ajout_seul', 'sels_de_pseudonymisation_en_ajout_seul', 'billetterie_en_ajout_seul', "
                + "'evenements_de_signature_en_ajout_seul', 'echanges_en_ajout_seul')", String.class);
        assertThat(fonctions).hasSize(43).allMatch(source -> source.contains("destruction_de_fin_de_contrat_en_cours"));
    }

    @Test
    @DisplayName("hors de l'exploitation, ni consignation ni exécution; hors de l'administration, aucune consultation")
    void reserve() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();

        mvc.perform(administration(post("/api/exploitation/etablissements/{code}/destructions", ici.code()), ici)
                .content("{}")).andExpect(status().isForbidden());
        mvc.perform(get("/api/destructions").header("X-Telesoin-Utilisateur", "inf")
                        .header("X-Telesoin-Etablissement", ici.code()).header("X-Telesoin-Roles", "ROLE_TS_INTERVENANT"))
                .andExpect(status().isForbidden());
        mvc.perform(exploitation(post("/api/exploitation/etablissements/{code}/destructions", ici.code())).content("""
                {"portee":"USAGER","usager":"%s","donneePar":"M","recueLe":"2026-01-01","echeance":"2026-02-01"}
                """.formatted(UUID.randomUUID()))).andExpect(status().isNotFound());
    }
}
