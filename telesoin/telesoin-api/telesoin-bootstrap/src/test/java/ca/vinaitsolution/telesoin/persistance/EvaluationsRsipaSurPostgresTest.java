package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.application.usager.ContratDuDepotDesEvaluationsRsipa;
import ca.vinaitsolution.telesoin.application.usager.ContratDuDepotDesFormatsRsipa;
import ca.vinaitsolution.telesoin.application.usager.ContratDuRepertoireRsipaDesUsagers;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.usager.DepotEvaluationsRsipa;
import ca.vinaitsolution.telesoin.domain.usager.DepotFormatsRsipa;
import ca.vinaitsolution.telesoin.domain.usager.RepertoireRsipaDesUsagers;
import ca.vinaitsolution.telesoin.domain.usager.UsagerApparie;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataAccessException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Addenda 1, Q13 (ADR-0177, Liquibase 220), sur la vraie base : les contrats des trois ports communs aux doubles en
 * mémoire; un export du RSIPA essayé à blanc puis versé — ligne sûre, ligne ambiguë tranchée, ligne rejetée —, relu
 * à la fiche avec sa provenance; un second versement sans effet; un format décrit par l'établissement; l'ajout seul,
 * le cloisonnement et les commentaires tenus par la base; les refus par défaut; les gestes journalisés.
 */
@AutoConfigureMockMvc
@DisplayName("Évaluations du RSIPA lues d'un fichier CSV sur PostgreSQL (addenda 1, Q13; ADR-0177)")
class EvaluationsRsipaSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final AtomicInteger NAMS = new AtomicInteger();
    private static final String ENTETE = "NAM;NO_USAGER_RSIPA;NOM;DATE_EVALUATION;PROFIL_ISO_SMAF;SCORE_SMAF;"
            + "TYPE_EVALUATION;NO_EVALUATION;SOMMAIRE_OEMC";

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private DepotEvaluationsRsipa evaluations;
    @Autowired private DepotFormatsRsipa formats;
    @Autowired private RepertoireRsipaDesUsagers repertoire;

    private static String nam() {
        int rang = NAMS.getAndIncrement();
        String debut = "RSIP4003%02d%d".formatted(1 + rang % 28, rang / 28 % 10);
        return IntStream.rangeClosed(0, 9).mapToObj(chiffre -> debut + chiffre)
                .filter(NumeroAssuranceMaladie::estValide).findFirst().orElseThrow();
    }

    private UUID inscrire(IdentifiantEtablissement ici, String nam, String nom, String prenom) {
        UUID usager = UUID.randomUUID();
        jdbc.update("insert into usager (identifiant, etablissement, nam, nom, prenom, date_naissance, source, creee_a, "
                + "creee_par) values (?, ?, ?, ?, ?, ?, 'SAISIE_MANUELLE', ?, 'essai.rsipa')", usager, ici.code(), nam,
                nom, prenom, Date.valueOf("1948-03-12"), Timestamp.from(Instant.now()));
        return usager;
    }

    private UUID systeme(IdentifiantEtablissement ici, String code) {
        List<UUID> trouves = jdbc.queryForList("select id from valeur_referentiel where etablissement = ? and "
                + "type_cle = 'systeme-source' and code = ?", UUID.class, ici.code(), code);
        if (!trouves.isEmpty()) {
            return trouves.getFirst();
        }
        UUID id = UUID.randomUUID();
        jdbc.update("insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif) "
                + "values (?, ?, 'systeme-source', ?, null, 99, true)", id, ici.code(), code);
        return id;
    }

    private void identifier(IdentifiantEtablissement ici, UUID usager, Map<String, String> identifiants) {
        if (identifiants.isEmpty()) {
            return;
        }
        jdbc.update("insert into fiche_usager (usager_id, etablissement, version) values (?, ?, 1)", usager,
                ici.code());
        int rang = 1;
        for (Map.Entry<String, String> identifiant : identifiants.entrySet()) {
            jdbc.update("insert into fiche_usager_identifiant_source (usager_id, etablissement, rang, "
                    + "systeme_valeur_id, valeur) values (?, ?, ?, ?, ?)", usager, ici.code(), rang++,
                    systeme(ici, identifiant.getKey()), identifiant.getValue());
        }
    }

    @Nested
    @DisplayName("Contrat du dépôt des évaluations")
    class ContratDesEvaluations extends ContratDuDepotDesEvaluationsRsipa {

        @Override
        protected DepotEvaluationsRsipa depot() {
            return evaluations;
        }

        @Override
        protected IdentifiantEtablissement etablissement() {
            return nouvelEtablissement();
        }

        @Override
        protected IdentifiantUsager usager(IdentifiantEtablissement etablissement) {
            return new IdentifiantUsager(UUID.randomUUID());
        }
    }

    @Nested
    @DisplayName("Contrat du dépôt des formats")
    class ContratDesFormats extends ContratDuDepotDesFormatsRsipa {

        @Override
        protected DepotFormatsRsipa depot() {
            return formats;
        }

        @Override
        protected IdentifiantEtablissement etablissement() {
            return nouvelEtablissement();
        }
    }

    @Nested
    @DisplayName("Contrat du répertoire des usagers")
    class ContratDuRepertoire extends ContratDuRepertoireRsipaDesUsagers {

        @Override
        protected RepertoireRsipaDesUsagers repertoire() {
            return repertoire;
        }

        @Override
        protected IdentifiantEtablissement etablissement() {
            return nouvelEtablissement();
        }

        @Override
        protected UsagerApparie inscrire(IdentifiantEtablissement etablissement, String nom, String prenom,
                                         NumeroAssuranceMaladie nam, Map<String, String> identifiants) {
            UUID usager = EvaluationsRsipaSurPostgresTest.this.inscrire(etablissement, nam.valeur(), nom, prenom);
            identifier(etablissement, usager, identifiants);
            return new UsagerApparie(new IdentifiantUsager(usager), nom, prenom, java.time.LocalDate.of(1948, 3, 12));
        }

        @Override
        protected NumeroAssuranceMaladie nam() {
            return new NumeroAssuranceMaladie(EvaluationsRsipaSurPostgresTest.nam());
        }
    }

    private static MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete,
                                                      IdentifiantEtablissement etablissement, String role) {
        return requete.header("X-Telesoin-Utilisateur", "essai." + role.toLowerCase())
                .header("X-Telesoin-Etablissement", etablissement.code()).header("X-Telesoin-Roles", role)
                .contentType(MediaType.APPLICATION_JSON);
    }

    private static String fichier(List<Map<String, Object>> decisions, String... lignes) throws Exception {
        Map<String, Object> corps = new HashMap<>();
        corps.put("nom", "export-rsipa-2026-11.csv");
        corps.put("contenu", Base64.getEncoder().encodeToString(String.join("\r\n", lignes)
                .getBytes(StandardCharsets.UTF_8)));
        corps.put("decisions", decisions);
        return JSON.writeValueAsString(corps);
    }

    private JsonNode lire(MockHttpServletRequestBuilder requete, int attendu) throws Exception {
        var reponse = mvc.perform(requete).andReturn().getResponse();
        String corps = reponse.getContentAsString(StandardCharsets.UTF_8);
        assertThat(reponse.getStatus()).as(corps).isEqualTo(attendu);
        return JSON.readTree(corps);
    }

    private long journal(IdentifiantEtablissement ici, String acte) {
        return jdbc.queryForObject("select count(*) from journal_utilisation where etablissement = ? and acte = ? "
                + "and reussi", Long.class, ici.code(), acte);
    }

    @Test
    @DisplayName("Q13 — essai à blanc, versement des lignes sûres et tranchées, relu à la fiche, sans double versement")
    void essaiVersementEtProvenance() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String namLouise = nam();
        String namMarc = nam();
        UUID louise = inscrire(ici, namLouise, "Tremblay", "Louise");
        UUID marc = inscrire(ici, namMarc, "Gagnon", "Marc");
        identifier(ici, louise, Map.of("RSIPA", "R-1001"));
        identifier(ici, marc, Map.of("RSIPA", "R-1002"));
        String[] lignes = {ENTETE, namLouise + ";R-1001;Tremblay;2026-11-03;7;-38,5;Réévaluation;E-77;Aide au bain",
                namLouise + ";R-1002;;2026-10-01;9;;;;", namMarc + ";;;2026-11-03;15;;;;"};

        JsonNode essai = lire(comme(post("/api/registre-usagers/rsipa/essais"), ici, "ROLE_TS_INSCRIPTION")
                .content(fichier(null, lignes)), 200);
        assertThat(essai.get("comptes").get("aVerser").asInt()).isOne();
        assertThat(essai.get("comptes").get("ambigues").asInt()).isOne();
        assertThat(essai.get("comptes").get("rejetees").asInt()).isOne();
        assertThat(essai.get("lignes").get(1).get("motif").asString()).isEqualTo("IDENTIFIANTS_DISCORDANTS");
        assertThat(essai.toString()).as("le NAM lu n'est pas recopié").doesNotContain(namLouise);
        assertThat(jdbc.queryForObject("select count(*) from evaluation_rsipa where etablissement = ?", Long.class,
                ici.code())).as("l'essai ne verse rien").isZero();

        List<Map<String, Object>> decisions = List.of(Map.of("ligne", 3, "usager", marc.toString()));
        JsonNode versement = lire(comme(post("/api/registre-usagers/rsipa/versements"), ici, "ROLE_TS_INSCRIPTION")
                .content(fichier(decisions, lignes)), 201);
        assertThat(versement.get("comptes").get("versees").asInt()).isEqualTo(2);

        mvc.perform(comme(get("/api/registre-usagers/" + louise + "/evaluations-rsipa"), ici, "ROLE_TS_INTERVENANT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.evaluations.length()").value(1))
                .andExpect(jsonPath("$.evaluations[0].profil").value(7))
                .andExpect(jsonPath("$.evaluations[0].score").value(-38.5))
                .andExpect(jsonPath("$.evaluations[0].evalueeLe").value("2026-11-03"))
                .andExpect(jsonPath("$.evaluations[0].sommaire").value("Aide au bain"))
                .andExpect(jsonPath("$.evaluations[0].provenance.source").value("RSIPA"))
                .andExpect(jsonPath("$.evaluations[0].provenance.nomDuFichier").value("export-rsipa-2026-11.csv"))
                .andExpect(jsonPath("$.evaluations[0].provenance.ligne").value(2))
                .andExpect(jsonPath("$.evaluations[0].provenance.versionDuFormat").value(0))
                .andExpect(jsonPath("$.evaluations[0].provenance.importePar").value("essai.role_ts_inscription"));
        mvc.perform(comme(get("/api/registre-usagers/" + marc + "/evaluations-rsipa"), ici, "ROLE_TS_PILOTAGE"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.evaluations[0].provenance.ligne").value(3));

        JsonNode second = lire(comme(post("/api/registre-usagers/rsipa/versements"), ici, "ROLE_TS_INSCRIPTION")
                .content(fichier(List.of(), lignes)), 201);
        assertThat(second.get("comptes").get("dejaVersees").asInt()).isEqualTo(2);
        assertThat(second.get("comptes").get("versees").asInt()).isZero();
        assertThat(jdbc.queryForObject("select count(*) from evaluation_rsipa where etablissement = ?", Long.class,
                ici.code())).isEqualTo(2);
        assertThat(journal(ici, "ESSAYER_UN_IMPORT_RSIPA")).isOne();
        assertThat(journal(ici, "VERSER_UN_IMPORT_RSIPA")).isEqualTo(2);
        assertThat(journal(ici, "CONSULTER_LES_EVALUATIONS_RSIPA")).isEqualTo(2);
    }

    @Test
    @DisplayName("Q13 — l'établissement décrit le format de son export; la version décrite lit le fichier suivant")
    void formatDecrit() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID louise = inscrire(ici, nam(), "Tremblay", "Louise");
        identifier(ici, louise, Map.of("ICLSC", "C-557"));
        mvc.perform(comme(get("/api/registre-usagers/rsipa/format"), ici, "ROLE_TS_INSCRIPTION"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.enVigueur.gabarit").value(true))
                .andExpect(jsonPath("$.enVigueur.colonnes.PROFIL_ISO_SMAF").value("PROFIL_ISO_SMAF"));

        Map<String, Object> format = new HashMap<>();
        format.put("encodage", "WINDOWS_1252");
        format.put("separateur", "VIRGULE");
        format.put("dates", "JJ_MM_AAAA");
        format.put("systemeSource", "iclsc");
        format.put("colonnes", Map.of("IDENTIFIANT_SOURCE", "Usager", "DATE_EVALUATION", "Date", "PROFIL_ISO_SMAF",
                "Profil"));
        format.put("motif", "Export réel reçu de l'organisme");
        mvc.perform(comme(post("/api/registre-usagers/rsipa/format"), ici, "ROLE_TS_INSCRIPTION")
                        .content(JSON.writeValueAsString(format))).andExpect(status().isCreated())
                .andExpect(jsonPath("$.enVigueur.version").value(1))
                .andExpect(jsonPath("$.enVigueur.systemeSource").value("ICLSC"))
                .andExpect(jsonPath("$.versions.length()").value(1));
        Map<String, Object> corps = Map.of("nom", "reel.csv", "contenu", Base64.getEncoder().encodeToString(
                "Usager,Date,Profil\r\nC-557,03/11/2026,4".getBytes(java.nio.charset.Charset.forName("windows-1252"))));

        mvc.perform(comme(post("/api/registre-usagers/rsipa/essais"), ici, "ROLE_TS_INSCRIPTION")
                        .content(JSON.writeValueAsString(corps))).andExpect(status().isOk())
                .andExpect(jsonPath("$.versionDuFormat").value(1))
                .andExpect(jsonPath("$.lignes[0].issue").value("A_VERSER"))
                .andExpect(jsonPath("$.lignes[0].usager.identifiant").value(louise.toString()));
        assertThat(journal(ici, "DECRIRE_LE_FORMAT_RSIPA")).isOne();
    }

    @Test
    @DisplayName("Q13 — refus par défaut, cloisonnement, fichier refusé en clair, ajout seul et colonnes décrites")
    void refusEtAjoutSeul() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String namLouise = nam();
        UUID louise = inscrire(ici, namLouise, "Tremblay", "Louise");
        String ligne = namLouise + ";;;2026-11-03;7;;;;";
        lire(comme(post("/api/registre-usagers/rsipa/versements"), ici, "ROLE_TS_INSCRIPTION")
                .content(fichier(null, ENTETE, ligne)), 201);

        for (String role : List.of("ROLE_TS_INTERVENANT", "ROLE_TS_PILOTAGE", "ROLE_TS_USAGER")) {
            mvc.perform(comme(post("/api/registre-usagers/rsipa/essais"), ici, role).content(fichier(null, ENTETE,
                    ligne))).andExpect(status().isForbidden());
            mvc.perform(comme(get("/api/registre-usagers/rsipa/format"), ici, role)).andExpect(status().isForbidden());
        }
        mvc.perform(comme(get("/api/registre-usagers/" + louise + "/evaluations-rsipa"), ici, "ROLE_TS_USAGER"))
                .andExpect(status().isForbidden());
        mvc.perform(comme(get("/api/registre-usagers/" + louise + "/evaluations-rsipa"), nouvelEtablissement(),
                "ROLE_TS_PILOTAGE")).andExpect(status().isNotFound());
        mvc.perform(comme(post("/api/registre-usagers/rsipa/essais"), ici, "ROLE_TS_INSCRIPTION")
                        .content(fichier(null, "NAM;DATE", ligne))).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString(
                        "L'en-tête du fichier n'a pas les colonnes que le format nomme")));
        mvc.perform(comme(post("/api/registre-usagers/rsipa/essais"), ici, "ROLE_TS_INSCRIPTION")
                .content("{\"nom\":\"a.csv\",\"contenu\":\"pas du base64 !\"}")).andExpect(status().isBadRequest());

        assertThatThrownBy(() -> jdbc.update("update evaluation_rsipa set profil_iso_smaf = 1 where usager_id = ?",
                louise)).isInstanceOf(DataAccessException.class).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("delete from evaluation_rsipa where usager_id = ?", louise))
                .isInstanceOf(DataAccessException.class);
        for (String table : List.of("evaluation_rsipa", "format_import_rsipa")) {
            assertThat(jdbc.queryForObject("select relrowsecurity from pg_class where relname = ?", Boolean.class,
                    table)).as(table).isTrue();
            assertThat(jdbc.queryForObject("select count(*) from pg_attribute a join pg_class c on c.oid = a.attrelid "
                    + "where c.relname = ? and a.attnum > 0 and not a.attisdropped "
                    + "and col_description(c.oid, a.attnum) is null", Long.class, table)).as("sans commentaire : "
                    + table).isZero();
        }
        List<String> systemes = new ArrayList<>();
        lire(comme(get("/api/referentiels/systeme-source"), ici, "ROLE_TS_PILOTAGE"), 200)
                .forEach(valeur -> systemes.add(valeur.get("code").asString()));
        assertThat(systemes).as("le RSIPA est un système source semé").contains("RSIPA", "ICLSC", "IPM");
    }
}
