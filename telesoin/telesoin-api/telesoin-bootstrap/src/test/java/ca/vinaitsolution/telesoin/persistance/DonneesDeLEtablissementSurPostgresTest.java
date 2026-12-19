package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.donnees.EnTeteDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.ProducteurDePaquet;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.donnees.ClesOpenPgpDEssai;
import ca.vinaitsolution.telesoin.infrastructure.donnees.PerimetreDeLExport;
import ca.vinaitsolution.telesoin.infrastructure.donnees.ProducteurDePaquetZip;
import ca.vinaitsolution.telesoin.infrastructure.donnees.SchemaDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.donnees.TableDuSchema;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * FONC-S03, FONC-S04, FONC-T07 — sur la vraie base : l'export complet emporte toutes les données de
 * l'établissement, tables filles comprises, et aucune ligne d'un autre; le manifeste dit vrai; la
 * remise s'inscrit au registre des demandes; le dictionnaire couvre tout le schéma.
 */
@AutoConfigureMockMvc
@DisplayName("Données de l'établissement sur PostgreSQL (FONC-S03, FONC-S04, FONC-T07)")
class DonneesDeLEtablissementSurPostgresTest extends SurPostgresReel {

    private static final String EXPORT = "/api/administration/donnees/export";
    private static final String DEMANDES = "/api/administration/donnees/demandes";
    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private SchemaDeLaBase schema;
    @Autowired private ProducteurDePaquet producteur;
    @Autowired private javax.sql.DataSource source;
    @Autowired private org.springframework.transaction.PlatformTransactionManager transactions;
    @Autowired private ca.vinaitsolution.telesoin.domain.piecejointe.EntrepotDeDocuments entrepot;
    @Autowired private ca.vinaitsolution.telesoin.domain.cles.ChiffrementDesDonnees chiffrement;
    @Autowired private ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase cloisonnement;
    @Autowired private ca.vinaitsolution.telesoin.infrastructure.donnees.CodesDesAutresEtablissements codes;

    private static MockHttpServletRequestBuilder en(MockHttpServletRequestBuilder requete,
                                                   IdentifiantEtablissement etablissement, String roles) {
        return requete.header("X-Telesoin-Utilisateur", "admin.donnees")
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", roles)
                .contentType(MediaType.APPLICATION_JSON);
    }

    private static MockHttpServletRequestBuilder administration(MockHttpServletRequestBuilder requete,
                                                               IdentifiantEtablissement etablissement) {
        return en(requete, etablissement, "ROLE_TS_ADMINISTRATION");
    }

    /** Un usager, sa réponse, sa synthèse avec piste et élément, son compte et son second facteur. */
    private void peupler(IdentifiantEtablissement etablissement, String marque) {
        UUID usager = UUID.randomUUID();
        Timestamp maintenant = Timestamp.from(Instant.now());
        jdbc.update("insert into usager (identifiant, etablissement, nam, nom, prenom, date_naissance, source, "
                        + "creee_a, creee_par) values (?, ?, ?, ?, ?, ?, 'DOSSIER_CLINIQUE', ?, 'essai')",
                usager, etablissement.code(), "NAM" + marque, "Nom-" + marque, "Prenom, \"" + marque + "\"",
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
        String compte = "compte-" + marque;
        jdbc.update("insert into compte_utilisateur (identifiant, identifiant_metier, etablissement, nom_affichage, "
                        + "empreinte_mot_de_passe, actif, echecs_consecutifs, mot_de_passe_a_changer, creee_a) "
                        + "values (?, ?, ?, 'Compte', ?, true, 0, false, ?)",
                compte, compte, etablissement.code(), "empreinte-mdp-" + marque, maintenant);
        jdbc.update("insert into second_facteur (compte, secret, etat, echecs_consecutifs) values (?, ?, 'ACTIF', 0)",
                compte, "secret-totp-" + marque);
        StructureSadDEssai.peupler(jdbc, etablissement, usager, marque);
        FicheUsagerDEssai.peupler(jdbc, etablissement, usager, marque);
        MoteursIaDEssai.peupler(jdbc, etablissement, marque);
        ConsentementsParFinaliteDEssai.peupler(jdbc, etablissement, usager, marque);
        DemandesDEssai.peupler(jdbc, etablissement, usager, marque);
        PlansDInterventionDEssai.peupler(jdbc, etablissement, usager, marque);
        HorairesDEssai.peupler(jdbc, etablissement, marque);
        RapportsEtDictionnaireDEssai.peupler(jdbc, etablissement, compte, marque);
        FormulairesEnrichisDEssai.peupler(jdbc, etablissement, usager, marque);
        ConsignationDEssai.peupler(jdbc, etablissement, usager, marque);
        NotesProgressivesDEssai.peupler(jdbc, etablissement, usager, marque);
        PlanificationDEssai.peupler(jdbc, etablissement, usager, marque);
        SignaturesDEssai.peupler(jdbc, etablissement, usager, marque);
        ServicesRendusDEssai.peupler(jdbc, etablissement, usager, marque);
        ChargesDeCasDEssai.peupler(jdbc, etablissement, usager, marque);
        PartenairesDEssai.peupler(jdbc, etablissement, usager, marque);
        OperationsDeTerrainDEssai.peupler(jdbc, etablissement, usager, marque);
        FormatsDeFactureDEssai.peupler(jdbc, etablissement, marque);
        // Addenda 1, Q35 (224, ADR-0182) : un groupe d'échanges, ses messages, accusés, réactions et appels.
        EchangesDEssai.peupler(jdbc, etablissement, marque);
    }

    private static Map<String, byte[]> decompresser(byte[] archive) throws IOException {
        Map<String, byte[]> entrees = new LinkedHashMap<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(archive), StandardCharsets.UTF_8)) {
            for (ZipEntry entree = zip.getNextEntry(); entree != null; entree = zip.getNextEntry()) {
                entrees.put(entree.getName(), zip.readAllBytes());
            }
        }
        return entrees;
    }

    private static String sha256(byte[] octets) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(octets));
    }

    private static String texte(Map<String, byte[]> paquet, String nom) {
        return new String(paquet.get(nom), StandardCharsets.UTF_8);
    }

    private byte[] exporter(IdentifiantEtablissement etablissement, String demande) throws Exception {
        MockHttpServletRequestBuilder requete = administration(get(EXPORT), etablissement);
        if (demande != null) {
            requete.param("demande", demande);
        }
        return mvc.perform(requete)
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("application/zip"))
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"donnees-" + etablissement.code() + "-" + LocalDate.now(
                                java.time.ZoneId.of("America/Toronto")) + ".zip\""))
                .andReturn().getResponse().getContentAsByteArray();
    }

    @Test
    @DisplayName("ADR-0083 : la clé du destinataire s'enregistre; l'archive part chiffrée pour elle, et le journal le dit")
    void archiveChiffreePourLeDestinataire() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantEtablissement voisin = nouvelEtablissement();
        ClesOpenPgpDEssai.Trousseau trousseau = ClesOpenPgpDEssai.rsa3072();
        String cle = "/api/administration/donnees/cle-du-destinataire";
        mvc.perform(administration(get(cle), ici)).andExpect(status().isNoContent());
        mvc.perform(administration(put(cle), ici).content("{\"armure\":\"\"}")).andExpect(status().isBadRequest());
        mvc.perform(administration(put(cle), ici).content(JSON.writeValueAsString(
                        Map.of("armure", ClesOpenPgpDEssai.rsa(2048).armure()))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("trop faible")));
        mvc.perform(administration(put(cle), ici).content(JSON.writeValueAsString(
                        Map.of("armure", trousseau.armureSecrete()))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("clé privée")));
        mvc.perform(en(put(cle), ici, "ROLE_TS_INTERVENANT").content(JSON.writeValueAsString(
                Map.of("armure", trousseau.armure())))).andExpect(status().isForbidden());

        String empreinte = HexFormat.of().withUpperCase().formatHex(trousseau.publique().getPublicKey().getFingerprint());
        mvc.perform(administration(put(cle), ici).content(JSON.writeValueAsString(Map.of("armure", trousseau.armure()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.empreinte").value(empreinte))
                .andExpect(jsonPath("$.algorithme").value("RSA"))
                .andExpect(jsonPath("$.bits").value(3072))
                .andExpect(jsonPath("$.enregistreePar").value("admin.donnees"));
        mvc.perform(administration(get(cle), ici)).andExpect(status().isOk())
                .andExpect(jsonPath("$.empreinte").value(empreinte));
        mvc.perform(administration(get(cle), voisin)).andExpect(status().isNoContent());

        byte[] chiffre = mvc.perform(administration(get(EXPORT), ici))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/octet-stream"))
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"donnees-" + ici.code() + "-"
                        + LocalDate.now(java.time.ZoneId.of("America/Toronto")) + ".zip.gpg\""))
                .andReturn().getResponse().getContentAsByteArray();
        ClesOpenPgpDEssai.Dechiffre dechiffre = ClesOpenPgpDEssai.dechiffrer(chiffre, trousseau.secrete());

        assertThat(dechiffre.integre()).isTrue();
        assertThat(decompresser(dechiffre.contenu())).containsKeys("manifeste.json", "donnees/etablissement.csv");
        JsonNode preuve = JSON.readTree(mvc.perform(administration(get("/api/administration/donnees/paquets"), ici))
                .andReturn().getResponse().getContentAsString()).get(0);
        assertThat(preuve.get("empreinte").asString()).isEqualTo(sha256(dechiffre.contenu()));
        assertThat(preuve.at("/chiffrement/cleDuDestinataire").asString()).isEqualTo(empreinte);
        assertThat(preuve.at("/chiffrement/empreinte").asString()).isEqualTo(sha256(chiffre));
        assertThat(preuve.at("/chiffrement/octets").asLong()).isEqualTo(chiffre.length);
        assertThat(jdbc.queryForList("select precision_de_l_acte from journal_utilisation where etablissement = ? "
                + "and acte in ('EXPORTER_LES_DONNEES', 'ENREGISTRER_LA_CLE_DU_DESTINATAIRE') and reussi "
                + "order by survenu_a", String.class, ici.code()))
                .containsExactly("Clé du destinataire " + empreinte + " (RSA 3072 bits)",
                        "Archive chiffrée OpenPGP pour la clé " + empreinte);
        mvc.perform(en(get("/api/utilisation/journal/integrite"), ici, "ROLE_TS_ADMINISTRATION"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.integre").value(true));

        // Sans clé, l'archive du voisin part en clair, comme avant, et le journal le précise.
        decompresser(exporter(voisin, null));
        assertThat(jdbc.queryForObject("select precision_de_l_acte from journal_utilisation where etablissement = ? "
                + "and acte = 'EXPORTER_LES_DONNEES'", String.class, voisin.code())).startsWith("Archive en clair");
    }

    @Test
    @DisplayName("l'export emporte les données de l'établissement, tables filles comprises, et rien d'un autre")
    void cloisonnement() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantEtablissement voisin = nouvelEtablissement();
        String marqueIci = UUID.randomUUID().toString().substring(0, 8);
        String marqueVoisin = UUID.randomUUID().toString().substring(0, 8);
        peupler(ici, marqueIci);
        peupler(voisin, marqueVoisin);

        Map<String, byte[]> paquet = decompresser(exporter(ici, null));

        String tout = String.join("\n", paquet.values().stream()
                .map(octets -> new String(octets, StandardCharsets.UTF_8)).toList());
        assertThat(tout).doesNotContain(voisin.code(), marqueVoisin, "SQ-CN", "SQ-AT");
        assertThat(texte(paquet, "donnees/usager.csv"))
                .contains("NAM" + marqueIci, "\"Prenom, \"\"" + marqueIci + "\"\"\"", "1950-01-02");
        assertThat(texte(paquet, "donnees/reponse_questionnaire_ligne.csv")).contains("reponse-" + marqueIci);
        assertThat(texte(paquet, "donnees/synthese_piste_element.csv")).contains("element-" + marqueIci);
        assertThat(texte(paquet, "donnees/etablissement.csv")).contains(ici.code());
        // Lot A1 (071) : la structure SAD et les rattachements partent avec l'établissement, rien d'un autre.
        String territoire = ("TERR-" + marqueIci).toUpperCase();
        assertThat(texte(paquet, "donnees/territoire.csv")).contains(territoire);
        assertThat(texte(paquet, "donnees/point_de_service_service.csv")).contains(("UNITE-" + marqueIci).toUpperCase());
        assertThat(texte(paquet, "donnees/port_d_attache.csv")).contains("intervenant-" + marqueIci);
        assertThat(texte(paquet, "donnees/rattachement_usager.csv")).contains(territoire);
        assertThat(texte(paquet, "donnees/usager_programme.csv").lines().count()).isEqualTo(2);
        // Lot 10 (075) : l'historique des consentements par finalité part avec l'établissement, preuve comprise.
        assertThat(texte(paquet, "donnees/consentement_finalite.csv")).contains("texte-" + marqueIci)
                .contains("REVOCATION");
        assertThat(texte(paquet, "donnees/consentement_finalite.csv").lines().count()).isEqualTo(3);
        // Lot D1 (077) : les plans d'intervention et leurs versions partent avec l'établissement, rien d'un autre.
        assertThat(texte(paquet, "donnees/plan_intervention.csv")).contains("plan-" + marqueIci);
        assertThat(texte(paquet, "donnees/plan_intervention_version.csv")).contains("auteur-" + marqueIci);
        assertThat(texte(paquet, "donnees/plan_intervention_element.csv")).contains("objectif-" + marqueIci);
        assertThat(texte(paquet, "donnees/plan_intervention_responsable.csv")).contains("partenaire-" + marqueIci);
        assertThat(texte(paquet, "donnees/plan_intervention.csv").lines().count()).as("en-tête et un plan").isEqualTo(2);
        assertThat(texte(paquet, "donnees/parametre_localise.csv")).contains("auteur-" + marqueIci, territoire);
        // Lot B1 (073) : la fiche SAD, son historique et les consignes partent avec l'établissement, rien d'un autre.
        assertThat(texte(paquet, "donnees/fiche_usager.csv")).contains("preferences-" + marqueIci);
        assertThat(texte(paquet, "donnees/fiche_usager_adresse.csv")).contains("adresse-" + marqueIci);
        assertThat(texte(paquet, "donnees/fiche_usager_personne_ressource.csv")).contains("personne-" + marqueIci);
        assertThat(texte(paquet, "donnees/fiche_usager_identifiant_source.csv")).contains("source-" + marqueIci);
        assertThat(texte(paquet, "donnees/fiche_usager_version.csv")).contains("auteur-" + marqueIci);
        assertThat(texte(paquet, "donnees/fiche_usager_changement.csv")).contains("preferences-" + marqueIci);
        assertThat(texte(paquet, "donnees/consigne_securite.csv")).contains("consigne-" + marqueIci);
        // Addenda 1, Q15 (210, ADR-0172) : les milieux de vie déclarés partent avec l'établissement.
        assertThat(texte(paquet, "donnees/milieu_de_vie.csv")).contains("milieu-" + marqueIci);
        // Addenda 1, Q27 (214, ADR-0174) : les heures autorisées en allocation directe partent avec l'établissement.
        assertThat(texte(paquet, "donnees/heures_autorisees.csv")).contains("besoins-" + marqueIci);
        // Addenda 1, Q40 (218, ADR-0176) : administrations et suivi de la médication partent avec l'établissement.
        assertThat(texte(paquet, "donnees/administration_de_medicament.csv")).contains("dose-" + marqueIci);
        assertThat(texte(paquet, "donnees/observation_de_la_medication.csv")).contains("intervention-" + marqueIci);
        // Addenda 1, Q13 (220, ADR-0177) : les évaluations du RSIPA et le format d'import partent avec l'établissement.
        assertThat(texte(paquet, "donnees/evaluation_rsipa.csv")).contains("sommaire-" + marqueIci);
        assertThat(texte(paquet, "donnees/format_import_rsipa.csv")).contains("format-" + marqueIci);
        // Addenda 1, Q18 (222, ADR-0178) : partenaires nommés aux plans, accès, lectures et retraits partent avec
        // l'établissement.
        assertThat(texte(paquet, "donnees/partenaire_au_plan.csv")).contains("role-" + marqueIci);
        assertThat(texte(paquet, "donnees/retrait_partenaire_au_plan.csv")).contains("retrait-nomination-" + marqueIci);
        assertThat(texte(paquet, "donnees/acces_partenaire_au_plan.csv")).contains("PLAN_COMPLET");
        assertThat(texte(paquet, "donnees/retrait_acces_partenaire_au_plan.csv")).contains("retrait-acces-" + marqueIci);
        assertThat(texte(paquet, "donnees/consultation_plan_partenaire.csv")).contains("lecteur-" + marqueIci);
        assertThat(texte(paquet, "donnees/fiche_usager.csv").lines().count()).as("une ligne d'en-tête, une fiche").isEqualTo(2);
        // Addenda 1, Q35 (224, ADR-0182) : les échanges entre intervenants partent avec l'établissement.
        assertThat(texte(paquet, "donnees/fil_d_echange.csv")).contains("groupe-" + marqueIci)
                .doesNotContain("groupe-" + marqueVoisin);
        assertThat(texte(paquet, "donnees/participation_a_un_fil.csv")).contains("membre-" + marqueIci);
        assertThat(texte(paquet, "donnees/fin_de_participation_a_un_fil.csv").lines().count()).isEqualTo(2);
        assertThat(texte(paquet, "donnees/archivage_de_fil_d_echange.csv")).contains("archiviste-" + marqueIci);
        assertThat(texte(paquet, "donnees/message_d_echange.csv")).contains("auteur-" + marqueIci);
        assertThat(texte(paquet, "donnees/version_de_message_d_echange.csv")).contains("texte-" + marqueIci,
                "corrige-" + marqueIci);
        assertThat(texte(paquet, "donnees/suppression_de_message_d_echange.csv")).contains("moderateur-" + marqueIci);
        assertThat(texte(paquet, "donnees/piece_d_echange.csv")).contains("piece-" + marqueIci);
        assertThat(texte(paquet, "donnees/accuse_de_message_d_echange.csv")).contains("lecteur-" + marqueIci);
        assertThat(texte(paquet, "donnees/reaction_a_un_echange.csv")).contains("reagit-" + marqueIci);
        assertThat(texte(paquet, "donnees/appel_de_fil.csv")).contains("appelant-" + marqueIci);
        assertThat(texte(paquet, "donnees/invite_a_un_appel_de_fil.csv")).contains("invite-" + marqueIci);
        assertThat(texte(paquet, "donnees/choix_moteur_ia.csv")).contains("motif-" + marqueIci, "interpretation-local");
        // Lot C1 (076) : demandes, historique, orientations, commentaires et listes d'attente partent avec l'établissement.
        assertThat(texte(paquet, "donnees/demande_service.csv")).contains("objet-" + marqueIci);
        assertThat(texte(paquet, "donnees/demande_evenement.csv")).contains("auteur-" + marqueIci);
        assertThat(texte(paquet, "donnees/demande_orientation.csv")).contains("orientation-" + marqueIci);
        assertThat(texte(paquet, "donnees/demande_orientation_commentaire.csv")).contains("commentaire-" + marqueIci);
        assertThat(texte(paquet, "donnees/liste_attente_inscription.csv")).contains("auteur-" + marqueIci);
        assertThat(texte(paquet, "donnees/liste_attente_priorite.csv")).contains("auteur-" + marqueIci);
        // Lot E1 (080) : horaires, quarts, pauses, secteurs, exceptions et absences partent avec l'établissement.
        assertThat(texte(paquet, "donnees/horaire_type.csv")).contains("intervenant-" + marqueIci);
        assertThat(texte(paquet, "donnees/horaire_type_quart.csv")).contains("08:00");
        assertThat(texte(paquet, "donnees/horaire_type_pause.csv")).contains("12:30");
        assertThat(texte(paquet, "donnees/horaire_type_secteur.csv")).contains("SECTEUR-" + marqueIci);
        assertThat(texte(paquet, "donnees/horaire_exception.csv")).contains("exception-" + marqueIci);
        assertThat(texte(paquet, "donnees/horaire_exception_plage.csv")).contains("06:00");
        assertThat(texte(paquet, "donnees/absence_intervenant.csv")).contains("annulation-" + marqueIci);
        assertThat(texte(paquet, "donnees/horaire_type.csv").lines().count()).as("une ligne d'en-tête, une version")
                .isEqualTo(2);
        assertThat(texte(paquet, "donnees/demande_service.csv").lines().count()).as("une ligne d'en-tête, une demande")
                .isEqualTo(2);
        // Lot E2 (086) : interventions planifiées, occurrences, participants, avertissements acceptés et
        // compétences des intervenants partent avec l'établissement, et seulement les siennes.
        assertThat(texte(paquet, "donnees/intervention_planifiee.csv")).contains("lieu-" + marqueIci)
                .doesNotContain(marqueVoisin);
        assertThat(texte(paquet, "donnees/intervention_competence_requise.csv").lines().count()).isEqualTo(2);
        assertThat(texte(paquet, "donnees/occurrence_intervention.csv").lines().count()).isEqualTo(2);
        assertThat(texte(paquet, "donnees/participant_occurrence.csv")).contains("acceptation-" + marqueIci);
        assertThat(texte(paquet, "donnees/avertissement_accepte.csv")).contains("INDISPONIBILITE");
        assertThat(texte(paquet, "donnees/competence_intervenant.csv")).contains("planificateur-" + marqueIci);
        // Lot E3 (090) : remplacements, suspensions, reprises, occurrences touchées et transferts partent avec
        // l'établissement, et seulement les siens.
        assertThat(texte(paquet, "donnees/retrait_participant.csv")).contains("retire-" + marqueIci)
                .doesNotContain(marqueVoisin);
        assertThat(texte(paquet, "donnees/suspension_de_services.csv")).contains("suspension-" + marqueIci);
        assertThat(texte(paquet, "donnees/reprise_de_services.csv")).contains("reprise-" + marqueIci);
        assertThat(texte(paquet, "donnees/occurrence_suspendue.csv")).contains("SUSPENSION");
        assertThat(texte(paquet, "donnees/transfert_de_charge.csv")).contains("transfert-" + marqueIci)
                .doesNotContain(marqueVoisin);
        assertThat(texte(paquet, "donnees/element_transfere.csv")).contains("element-transfere-" + marqueIci);
        // Lot K1 (081) : vues de rapport, filtres, fiches du dictionnaire et correspondances partent avec l'établissement.
        assertThat(texte(paquet, "donnees/vue_de_rapport.csv")).contains("vue-" + marqueIci).doesNotContain(marqueVoisin);
        assertThat(texte(paquet, "donnees/vue_de_rapport_filtre.csv")).contains("filtre-" + marqueIci);
        assertThat(texte(paquet, "donnees/dictionnaire_entree.csv")).contains("definition-" + marqueIci);
        // Addenda 1, Q33 (216, ADR-0175) : les cibles de Santé Québec partent avec l'établissement.
        assertThat(texte(paquet, "donnees/cible_indicateur.csv")).contains("source-" + marqueIci);
        assertThat(texte(paquet, "donnees/dictionnaire_correspondance.csv")).contains("code-" + marqueIci)
                .doesNotContain(marqueVoisin);
        assertThat(texte(paquet, "dictionnaire.csv")).contains("vue_de_rapport", "dictionnaire_correspondance");
        assertThat(texte(paquet, "donnees/questionnaire_version.csv")).contains("MPOC-SYMPTOMES");
        // Lot A3 (079) : retraits de versions et saisies progressives partent avec l'établissement.
        assertThat(texte(paquet, "donnees/questionnaire_retrait.csv")).contains("retrait-" + marqueIci);
        assertThat(texte(paquet, "donnees/formulaire_saisie.csv")).contains("saisie-" + marqueIci);
        // Lot D2 (085) : règles, champs d'exercice, addenda et corrections de fiches partent avec l'établissement.
        assertThat(texte(paquet, "donnees/regle_de_consignation.csv")).contains("regle-" + marqueIci)
                .doesNotContain(marqueVoisin);
        assertThat(texte(paquet, "donnees/regle_de_consignation_champ.csv").lines().count()).isEqualTo(2);
        assertThat(texte(paquet, "donnees/champ_d_exercice_mouvement.csv")).contains("admin-" + marqueIci);
        assertThat(texte(paquet, "donnees/note_intervention_addenda.csv")).contains("addenda-" + marqueIci)
                .doesNotContain(marqueVoisin);
        assertThat(texte(paquet, "donnees/fiche_correction.csv")).contains("correction-" + marqueIci);
        // Critère 9.1 (146, ADR-0110) : les formats d'import des factures, leurs essais et mises en vigueur aussi.
        assertThat(texte(paquet, "donnees/format_de_facture.csv")).contains("format-" + marqueIci)
                .doesNotContain(marqueVoisin);
        assertThat(texte(paquet, "donnees/essai_de_format_de_facture.csv")).contains("essayeur-" + marqueIci);
        assertThat(texte(paquet, "donnees/mise_en_vigueur_de_format.csv")).contains("vigueur-" + marqueIci);
        // Lot D3 (099) : les ciblages des types de plan partent avec l'établissement.
        assertThat(texte(paquet, "donnees/type_de_plan_ciblage.csv")).contains("pilote-" + marqueIci)
                .doesNotContain(marqueVoisin);
        assertThat(texte(paquet, "donnees/type_de_plan_ciblage_code.csv")).contains("CODE-" + marqueIci)
                .doesNotContain(marqueVoisin);
        // Lot D4 (100) : brouillons de notes et gabarits partent avec l'établissement.
        assertThat(texte(paquet, "donnees/note_brouillon.csv")).contains("brouillon-" + marqueIci)
                .doesNotContain(marqueVoisin);
        assertThat(texte(paquet, "donnees/gabarit_de_note.csv")).contains("gabarit-" + marqueIci)
                .doesNotContain(marqueVoisin);
        // Lot A4 (087) : règles, documents signés et actes de signature partent avec l'établissement.
        assertThat(texte(paquet, "donnees/regle_de_signature.csv")).contains("regle-" + marqueIci)
                .doesNotContain(marqueVoisin);
        assertThat(texte(paquet, "donnees/document_signe.csv")).contains("signe-" + marqueIci);
        assertThat(texte(paquet, "donnees/acte_de_signature.csv")).contains("signataire-" + marqueIci);
        assertThat(texte(paquet, "donnees/sceau_de_signature.csv")).contains("sceau-" + marqueIci);
        // ADR-0126 (167) : signatures personnelles et leurs preuves partent avec l'établissement.
        assertThat(texte(paquet, "donnees/signature_personnelle.csv")).contains("personnelle-" + marqueIci)
                .doesNotContain("personnelle-" + marqueVoisin);
        assertThat(texte(paquet, "donnees/preuve_de_signature_personnelle.csv")).contains("preuve-" + marqueIci);
        assertThat(texte(paquet, "donnees/preuve_de_confirmation.csv")).contains("appel-" + marqueIci)
                .doesNotContain("appel-" + marqueVoisin);
        assertThat(texte(paquet, "donnees/compte_utilisateur.csv"))
                .startsWith("identifiant,identifiant_metier,etablissement,nom_affichage,actif,")
                .contains("compte-" + marqueIci)
                .doesNotContain("empreinte-mdp-");
        assertThat(paquet).doesNotContainKeys("donnees/second_facteur.csv", "donnees/databasechangelog.csv",
                "donnees/modele_parametrage.csv");
        assertThat(tout).doesNotContain("secret-totp-");
    }

    @Test
    @DisplayName("l'export d'un établissement de démonstration n'emporte aucune donnée de l'autre")
    void cloisonnementSurLaDemonstration() throws Exception {
        Map<String, byte[]> paquet = decompresser(exporter(IdentifiantEtablissement.capitaleNationale(), null));

        String tout = String.join("\n", paquet.values().stream()
                .map(octets -> new String(octets, StandardCharsets.UTF_8)).toList());
        List<String> namsDeLAbitibi = jdbc.queryForList("select nam from usager where etablissement = 'SQ-AT'",
                String.class);
        assertThat(namsDeLAbitibi).isNotEmpty();
        assertThat(tout).doesNotContain("SQ-AT").doesNotContain(namsDeLAbitibi);
        assertThat(texte(paquet, "donnees/usager.csv").lines().count() - 1).isEqualTo(
                jdbc.queryForObject("select count(*) from usager where etablissement = 'SQ-CN'", Long.class));
    }

    /**
     * Devis 22.2 (ADR-0113) : le paquet de la démonstration porte le dossier de chaque usager en Bundle FHIR R4, une
     * ligne chacun; {@code -Dexemple-fhir-paquet.consigner=true} dépose l'exemple à côté de la description de 20.2.
     */
    @Test
    @DisplayName("22.2 — les dossiers de la démonstration en FHIR R4 au paquet, un Bundle par usager, règles minimales")
    void dossiersFhirDuPaquet() throws Exception {
        Map<String, byte[]> paquet = decompresser(exporter(IdentifiantEtablissement.capitaleNationale(), null));
        List<String> lignes = texte(paquet, "fhir/dossiers.ndjson").lines().toList();
        assertThat((long) lignes.size()).isEqualTo(jdbc.queryForObject(
                "select count(*) from usager where etablissement = 'SQ-CN'", Long.class));
        assertThat(paquet).doesNotContainKey("fhir/dossiers-non-produits.ndjson");
        for (String ligne : lignes) {
            byte[] bundle = ligne.getBytes(StandardCharsets.UTF_8);
            assertThat(ca.vinaitsolution.telesoin.infrastructure.chronologie.ReglesMinimalesFhirR4.violations(bundle))
                    .isEmpty();
            assertThat(JSON.readTree(bundle).get("type").asString()).isEqualTo("document");
        }
        JsonNode decrit = java.util.stream.StreamSupport.stream(JSON.readTree(paquet.get("manifeste.json"))
                .get("fichiers").spliterator(), false).filter(fichier -> fichier.get("nom").asString()
                .equals("fhir/dossiers.ndjson")).findFirst().orElseThrow();
        assertThat(decrit.get("lignes").asInt()).isEqualTo(lignes.size());
        if (Boolean.getBoolean("exemple-fhir-paquet.consigner")) {
            java.nio.file.Files.write(java.nio.file.Path.of("../../../docs/XX977349-261102/analyse/05_gouvernance/"
                    + "16_exemple_paquet_fhir_r4.ndjson"), paquet.get("fhir/dossiers.ndjson"));
        }
    }

    @Test
    @DisplayName("ADR-0113 : un dossier qu'aucun Bundle ne rend est dit, avec sa raison, sans arrêter l'export")
    void dossierNonProduit() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        peupler(ici, "fhir");
        Map<String, byte[]> paquet = decompresser(exporter(ici, null));
        assertThat(texte(paquet, "fhir/dossiers-non-produits.ndjson")).contains("numéro d'assurance maladie");
        assertThat(paquet).doesNotContainKey("fhir/dossiers.ndjson");
    }

    @Test
    @DisplayName("le manifeste dit vrai : chaque fichier, ses lignes, son empreinte; l'archive est celle inscrite")
    void manifesteVerifiable() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        peupler(ici, "manifeste");

        byte[] archive = exporter(ici, null);
        Map<String, byte[]> paquet = decompresser(archive);
        JsonNode manifeste = JSON.readTree(paquet.get("manifeste.json"));

        assertThat(manifeste.get("etablissement").asString()).isEqualTo(ici.code());
        assertThat(manifeste.get("versionDuSchema").asString()).isEqualTo(jdbc.queryForObject(
                "select id from databasechangelog order by orderexecuted desc limit 1", String.class));
        List<String> decrits = new ArrayList<>();
        for (JsonNode fichier : manifeste.get("fichiers")) {
            String nom = fichier.get("nom").asString();
            decrits.add(nom);
            assertThat(sha256(paquet.get(nom))).as(nom).isEqualTo(fichier.get("sha256").asString());
            assertThat((long) paquet.get(nom).length).as(nom).isEqualTo(fichier.get("octets").asLong());
            if (nom.startsWith("donnees/")) {
                assertThat(texte(paquet, nom).split("\r\n", -1).length - 2).as(nom)
                        .isEqualTo(fichier.get("lignes").asInt());
            }
        }
        // Le sceau scelle le manifeste (ADR-0113) : il n'y est donc pas décrit, et porte son empreinte.
        assertThat(decrits).containsExactlyInAnyOrderElementsOf(paquet.keySet().stream()
                .filter(nom -> !nom.startsWith("manifeste.")).toList());
        JsonNode sceau = JSON.readTree(paquet.get("manifeste.sceau.json"));
        assertThat(sceau.get("empreinte").asString()).isEqualTo(sha256(paquet.get("manifeste.json")));
        assertThat(sceau.get("fournisseur").asString()).isEqualTo("interne");

        mvc.perform(administration(get("/api/administration/donnees/paquets"), ici))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].empreinte").value(sha256(archive)))
                .andExpect(jsonPath("$[0].octets").value(archive.length))
                .andExpect(jsonPath("$[0].identifiant").value(manifeste.get("paquet").asString()))
                .andExpect(jsonPath("$[0].fichiers.length()").value(paquet.size()));
        mvc.perform(administration(get("/api/utilisation/journal"), ici))
                .andExpect(jsonPath("$.elements[?(@.acte == 'EXPORTER_LES_DONNEES')].reussi").value(true));
    }

    @Test
    @DisplayName("Devis 22.2 — chaque table est aussi en JSON Lines, typée, et le paquet se réimporte à l'identique")
    void reimportDesJsonLignes() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantEtablissement voisin = nouvelEtablissement();
        String marque = UUID.randomUUID().toString().substring(0, 8);
        peupler(ici, marque);
        peupler(voisin, UUID.randomUUID().toString().substring(0, 8));
        // Seule colonne binaire du schéma : la photo du profil, en Base64 dans le paquet.
        jdbc.update("insert into profil_utilisateur (identifiant_utilisateur, etablissement, nom_affichage, photo, "
                        + "photo_type, photo_deposee_a) values (?, ?, 'Compte', ?, 'image/png', ?)",
                "compte-" + marque, ici.code(), new byte[] {0, 1, 2, (byte) 0xff}, Timestamp.from(Instant.now()));

        byte[] archive = exporter(ici, null);
        Map<String, byte[]> paquet = decompresser(archive);

        String usagers = texte(paquet, "donnees-jsonl/usager.jsonl");
        JsonNode usager = JSON.readTree(usagers.lines().filter(ligne -> ligne.contains("NAM" + marque)).findFirst()
                .orElseThrow());
        assertThat(usager.get("date_naissance").asString()).isEqualTo("1950-01-02");
        assertThat(usager.get("prenom").asString()).isEqualTo("Prenom, \"" + marque + "\"");
        JsonNode compte = JSON.readTree(texte(paquet, "donnees-jsonl/compte_utilisateur.jsonl").lines()
                .filter(ligne -> ligne.contains("compte-" + marque)).findFirst().orElseThrow());
        assertThat(compte.get("actif").isBoolean()).isTrue();
        assertThat(compte.get("echecs_consecutifs").isNumber()).isTrue();
        assertThat(compte.has("empreinte_mot_de_passe")).isFalse();
        JsonNode dictionnaire = JSON.readTree(paquet.get("dictionnaire.json"));
        assertThat(dictionnaire.get("format").asString()).isEqualTo("telesoin-paquet-de-donnees/2");
        assertThat(dictionnaire.get("tables").get(0).get("fichierJsonLignes").asString()).startsWith("donnees-jsonl/");
        assertThat(paquet.keySet().stream().filter(nom -> nom.startsWith("donnees-jsonl/")).count())
                .isEqualTo(paquet.keySet().stream().filter(nom -> nom.startsWith("donnees/")).count());

        List<ReimportDuPaquet.Rapprochement> rapprochements = new ReimportDuPaquet(jdbc, schema, codes).rapprocher(archive, ici);

        assertThat(rapprochements).hasSizeGreaterThan(70);
        assertThat(rapprochements).filteredOn(rapprochement -> !rapprochement.concorde())
                .as("tables dont le réimport ne concorde pas avec la base").isEmpty();
        assertThat(rapprochements).filteredOn(rapprochement -> rapprochement.table().equals("profil_utilisateur"))
                .singleElement().satisfies(profil -> assertThat(profil.lignesReimportees()).isPositive());
        assertThat(rapprochements).filteredOn(rapprochement -> rapprochement.table().equals("usager"))
                .singleElement().satisfies(lu -> assertThat(lu.lignesEnBase()).isEqualTo(1));
    }

    @Test
    @DisplayName("chaque table du schéma est classée, et chaque table et colonne exportée a sa signification")
    void dictionnaireComplet() {
        List<TableDuSchema> tables = schema.tables();
        List<PerimetreDeLExport.TableExportee> exportees = new PerimetreDeLExport().selectionner(tables);

        assertThat(exportees).hasSizeGreaterThan(70);
        List<String> sansSignification = new ArrayList<>();
        for (PerimetreDeLExport.TableExportee table : exportees) {
            if (table.table().description().isBlank()) {
                sansSignification.add(table.table().nom());
            }
            table.table().colonnes().stream().filter(colonne -> colonne.description().isBlank())
                    .forEach(colonne -> sansSignification.add(table.table().nom() + "." + colonne.nom()));
        }
        assertThat(sansSignification).as("tables et colonnes exportées sans commentaire en base").isEmpty();
    }

    @Test
    @DisplayName("FONC-S04 — la demande de l'organisme est consignée, puis remise par l'export qui y répond, une fois")
    void demandeDeTransmission() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantEtablissement voisin = nouvelEtablissement();
        LocalDate aujourdhui = LocalDate.now(java.time.ZoneId.of("America/Toronto"));
        String corps = """
                {"objet":"Dossiers des usagers suivis","recueLe":"%s","echeance":"%s"}
                """.formatted(aujourdhui.minusDays(2), aujourdhui.plusDays(5));

        String consignee = mvc.perform(administration(post(DEMANDES), ici).content(corps))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.situation").value("EN_COURS"))
                .andExpect(jsonPath("$.joursRestants").value(5))
                .andExpect(jsonPath("$.consigneePar").value("admin.donnees"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String demande = JSON.readTree(consignee).get("identifiant").asString();
        String chezLeVoisin = JSON.readTree(mvc.perform(administration(post(DEMANDES), voisin).content(corps))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8)).get("identifiant").asString();

        byte[] archive = exporter(ici, demande);

        mvc.perform(administration(get(DEMANDES), ici))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].situation").value("REMISE_DANS_LE_DELAI"))
                .andExpect(jsonPath("$[0].remise.empreinte").value(sha256(archive)));
        mvc.perform(administration(get(EXPORT), ici).param("demande", demande))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(administration(get(EXPORT), ici).param("demande", chezLeVoisin))
                .andExpect(status().isNotFound());
        mvc.perform(administration(get(DEMANDES), voisin))
                .andExpect(jsonPath("$[0].situation").value("EN_COURS"));
        mvc.perform(administration(post(DEMANDES), ici).content("""
                        {"objet":"Échéance impossible","recueLe":"%s","echeance":"%s"}
                        """.formatted(aujourdhui, aujourdhui.minusDays(1))))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    @DisplayName("hors de l'administration, ni export, ni paquets, ni registre")
    void reserveALAdministration() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();

        mvc.perform(en(get(EXPORT), ici, "ROLE_TS_INTERVENANT")).andExpect(status().isForbidden());
        mvc.perform(en(get("/api/administration/donnees/paquets"), ici, "ROLE_TS_PILOTAGE"))
                .andExpect(status().isForbidden());
        mvc.perform(en(get(DEMANDES), ici, "ROLE_TS_EXTRACTION")).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("des contenus sans sceau ni dossier FHIR : le paquet garde ses tables et son manifeste, sans fhir/ ni sceau")
    void contenusSansSceauNiDossier() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        peupler(ici, "sanssceau");
        ProducteurDePaquetZip.Contenus contenus = new ProducteurDePaquetZip.Contenus(entrepot, chiffrement);
        ProducteurDePaquetZip sansSceau = new ProducteurDePaquetZip(schema, source, transactions, contenus,
                new ca.vinaitsolution.telesoin.infrastructure.sgbd.DialectePostgres(), codes);
        java.io.ByteArrayOutputStream archive = new java.io.ByteArrayOutputStream();

        sansSceau.produire(new EnTeteDuPaquet(UUID.randomUUID(), ici, Instant.now(), "admin"), archive);

        Map<String, byte[]> paquet = decompresser(archive.toByteArray());
        assertThat(paquet).containsKeys("manifeste.json", "dictionnaire.json", "donnees/usager.csv");
        assertThat(texte(paquet, "donnees/usager.csv")).contains("Nom-sanssceau");
        assertThat(paquet.keySet()).noneMatch(nom -> nom.startsWith("fhir/"))
                .doesNotContain("manifeste.sceau.json", "manifeste.p7s");
    }

    @Test
    @DisplayName("une destination qui cède interrompt l'export par une erreur, sans preuve inscrite")
    void destinationEnEchec() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        OutputStream rompue = new OutputStream() {
            @Override
            public void write(int octet) throws IOException {
                throw new IOException("connexion rompue");
            }
        };
        EnTeteDuPaquet entete = new EnTeteDuPaquet(UUID.randomUUID(), ici, Instant.now(), "admin");

        assertThatThrownBy(() -> producteur.produire(entete, rompue)).isInstanceOf(UncheckedIOException.class);
        assertThat(jdbc.queryForObject("select count(*) from paquet_de_donnees where etablissement = ?",
                Long.class, ici.code())).isZero();
    }
}
