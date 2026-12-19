package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.application.plan.ContratDuDepotDesGabaritsDePlan;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.plan.DepotGabaritsDePlan;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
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
 * Critère 4.2, point ambigu 4.2 (ADR-0142, Liquibase 193 et 194), sur la vraie base : le contrat du dépôt des gabarits
 * commun au double en mémoire; l'ajout seul tenu par la base; un gabarit de départ du dépôt importé, activé pour le
 * PTI, puis un PTI ouvert et révisé selon ses rubriques, relu à l'identique; rien ne franchit l'établissement.
 */
@AutoConfigureMockMvc
@DisplayName("Gabarits de plan sur PostgreSQL (critère 4.2, ADR-0142)")
class GabaritsDePlanSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final AtomicInteger NAMS = new AtomicInteger();
    private static final Path PTI = Path.of("..", "..", "gabarits-de-plan", "pti-oiiq.json");

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private DepotGabaritsDePlan depot;

    @Nested
    @DisplayName("Contrat du dépôt des gabarits de plan")
    class Contrat extends ContratDuDepotDesGabaritsDePlan {

        @Override
        protected DepotGabaritsDePlan depot() {
            return depot;
        }

        @Override
        protected IdentifiantEtablissement etablissement() {
            return nouvelEtablissement();
        }

        @Override
        protected IdentifiantValeur typeDePlan(IdentifiantEtablissement etablissement) {
            try {
                return new IdentifiantValeur(UUID.fromString(type(etablissement, "Plan thérapeutique infirmier")));
            } catch (Exception illisible) {
                throw new IllegalStateException(illisible);
            }
        }
    }

    private static MockHttpServletRequestBuilder en(MockHttpServletRequestBuilder requete,
                                                   IdentifiantEtablissement etablissement, String role) {
        return requete.header("X-Telesoin-Utilisateur", "essai." + role.toLowerCase())
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", role)
                .contentType(MediaType.APPLICATION_JSON);
    }

    private JsonNode lire(MockHttpServletRequestBuilder requete) throws Exception {
        return JSON.readTree(mvc.perform(requete).andExpect(status().is2xxSuccessful()).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8));
    }

    private String type(IdentifiantEtablissement etablissement, String libelle) throws Exception {
        for (JsonNode type : lire(en(get("/api/plans-d-intervention/types"), etablissement, "ROLE_TS_INTERVENANT"))) {
            if (type.get("libelle").asString().startsWith(libelle)) {
                return type.get("identifiant").asString();
            }
        }
        throw new AssertionError("type absent : " + libelle);
    }

    private UUID usager(IdentifiantEtablissement etablissement) {
        int rang = NAMS.getAndIncrement();
        String debut = "GABA4001%02d%d".formatted(1 + rang % 28, rang / 28 % 10);
        String nam = IntStream.rangeClosed(0, 9).mapToObj(chiffre -> debut + chiffre)
                .filter(NumeroAssuranceMaladie::estValide).findFirst().orElseThrow();
        UUID usager = UUID.randomUUID();
        jdbc.update("insert into usager (identifiant, etablissement, nam, nom, prenom, date_naissance, source, "
                        + "creee_a, creee_par) values (?, ?, ?, 'Gagnon', 'Paul', ?, 'SAISIE_MANUELLE', ?, 'essai')",
                usager, etablissement.code(), nam, java.sql.Date.valueOf(LocalDate.of(1940, 1, 1)),
                Timestamp.from(Instant.now()));
        return usager;
    }

    /** Importe le gabarit de départ du PTI et l'active pour le type PTI; rend l'identifiant du type. */
    private String adopterLePti(IdentifiantEtablissement ici) throws Exception {
        String fichier = Files.readString(PTI);
        mvc.perform(en(post("/api/plans-d-intervention/gabarits/apercu"), ici, "ROLE_TS_PILOTAGE").content(fichier))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gabarit.version").value(1))
                .andExpect(jsonPath("$.remplace").doesNotExist());
        assertThat(jdbc.queryForObject("select count(*) from gabarit_de_plan where etablissement = ?", Long.class,
                ici.code())).as("l'aperçu n'écrit rien").isZero();
        mvc.perform(en(post("/api/plans-d-intervention/gabarits"), ici, "ROLE_TS_PILOTAGE").content(fichier))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.aConfirmer").value(true))
                .andExpect(jsonPath("$.sections[0].libelle").value("Constats de l'évaluation"));
        String type = type(ici, "Plan thérapeutique infirmier");
        mvc.perform(en(put("/api/plans-d-intervention/gabarits/activations/{type}", type), ici, "ROLE_TS_PILOTAGE")
                        .content("{\"code\":\"pti-oiiq\",\"version\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gabarit").value("pti-oiiq"));
        return type;
    }

    @Test
    @DisplayName("un PTI s'ouvre et se révise selon le gabarit importé; les inscriptions se relisent à l'identique")
    void ptiSelonLeGabarit() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String type = adopterLePti(ici);
        mvc.perform(en(get("/api/plans-d-intervention/types/{type}/gabarit", type), ici, "ROLE_TS_INTERVENANT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gabarit.code").value("pti-oiiq"));
        UUID usager = usager(ici);
        String plan = lire(en(post("/api/plans-d-intervention/usagers/{usager}", usager), ici, "ROLE_TS_INTERVENANT")
                .content("""
                        {"type":"%s","titre":"PTI de M. Gagnon","contenu":{"enVigueurLe":"2026-10-01","elements":[],
                         "inscriptions":[{"section":"constats","inscriteLe":"2026-10-01","initiales":"JT",
                           "valeurs":{"probleme-ou-besoin":"Plaie de pression au talon","heure":"09:30"}},
                          {"section":"directives","inscriteLe":"2026-10-01","initiales":"JT",
                           "valeurs":{"constat":"1","directive":"Pansement aux deux jours"}}]}}
                        """.formatted(type))).get("identifiant").asString();
        JsonNode lu = lire(en(get("/api/plans-d-intervention/usagers/{usager}/{plan}", usager, plan), ici,
                "ROLE_TS_INTERVENANT"));
        assertThat(lu.get("gabarit").get("code").asString()).isEqualTo("pti-oiiq");
        JsonNode constat = lu.get("courante").get("inscriptions").get(0);
        assertThat(constat.get("numero").asInt()).isOne();
        assertThat(constat.get("valeurs").get("heure").asString()).isEqualTo("09:30");

        mvc.perform(en(post("/api/plans-d-intervention/usagers/{usager}/{plan}/versions", usager, plan), ici,
                        "ROLE_TS_INTERVENANT").content("""
                        {"versionLue":1,"contenu":{"enVigueurLe":"2026-10-15","motif":"Plaie guérie","elements":[],
                         "inscriptions":[{"cle":"%s","section":"constats","inscriteLe":"2026-10-01","initiales":"JT",
                           "valeurs":{"probleme-ou-besoin":"Plaie de pression au talon","heure":"09:30"},
                           "closeLe":"2026-10-15","closePar":"JT"},
                          {"cle":"%s","section":"directives","inscriteLe":"2026-10-01","initiales":"JT",
                           "valeurs":{"constat":"1","directive":"Pansement aux deux jours"},
                           "closeLe":"2026-10-15","closePar":"JT"},
                          {"section":"constats","inscriteLe":"2026-10-15","initiales":"JT",
                           "valeurs":{"probleme-ou-besoin":"Risque de chute"}}]}}
                        """.formatted(constat.get("cle").asString(),
                        lu.get("courante").get("inscriptions").get(1).get("cle").asString())))
                .andExpect(status().isCreated());
        JsonNode comparaison = lire(en(get("/api/plans-d-intervention/usagers/{usager}/{plan}/comparaison", usager,
                plan).param("de", "1").param("a", "2"), ici, "ROLE_TS_INTERVENANT"));
        assertThat(comparaison.get("inscriptions")).extracting(changement -> changement.get("natureEnClair").asString())
                .containsExactly("Close", "Close", "Inscrite");
        assertThat(jdbc.queryForObject("select count(*) from plan_intervention_inscription where usager_id = ?",
                Long.class, usager)).as("deux inscriptions en version 1, trois en version 2").isEqualTo(5);
        assertThat(jdbc.queryForObject("select gabarit_code from plan_intervention_version where usager_id = ? "
                + "and numero = 2", String.class, usager)).isEqualTo("pti-oiiq");

        assertThatThrownBy(() -> jdbc.update("update plan_intervention_inscription set initiales = 'XX' "
                + "where usager_id = ?", usager)).isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update("delete from plan_intervention_inscription where usager_id = ?", usager))
                .isInstanceOf(DataAccessException.class);
    }

    @Test
    @DisplayName("la base refuse de réécrire un gabarit ou une activation, et une activation à demi nommée")
    void ajoutSeul() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        adopterLePti(ici);
        assertThatThrownBy(() -> jdbc.update("update gabarit_de_plan set libelle_fr = 'x' where etablissement = ?",
                ici.code())).isInstanceOf(DataAccessException.class).hasMessageContaining("immuable");
        assertThatThrownBy(() -> jdbc.update("delete from gabarit_de_plan_activation where etablissement = ?",
                ici.code())).isInstanceOf(DataAccessException.class).hasMessageContaining("immuable");
        assertThatThrownBy(() -> jdbc.execute("truncate gabarit_de_plan cascade"))
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update("insert into gabarit_de_plan_activation (etablissement, type_valeur_id, "
                        + "gabarit_code, active_par, active_a) select etablissement, type_valeur_id, 'pti', 'x', now() "
                        + "from gabarit_de_plan_activation where etablissement = ?", ici.code()))
                .isInstanceOf(DataAccessException.class);
    }

    @Test
    @DisplayName("frontière et refus : 400 format inconnu, 403 sans la permission, 404 version absente, 422 rubrique vide")
    void refus() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantEtablissement ailleurs = nouvelEtablissement();
        String type = adopterLePti(ici);
        String fichier = Files.readString(PTI);
        mvc.perform(en(post("/api/plans-d-intervention/gabarits"), ici, "ROLE_TS_PILOTAGE")
                        .content(fichier.replace("telesoin.gabarit-de-plan/1", "autre/2")))
                .andExpect(status().isBadRequest());
        mvc.perform(en(get("/api/plans-d-intervention/gabarits"), ici, "ROLE_TS_INTERVENANT"))
                .andExpect(status().isForbidden());
        mvc.perform(en(put("/api/plans-d-intervention/gabarits/activations/{type}", type(ailleurs,
                        "Plan thérapeutique infirmier")), ailleurs, "ROLE_TS_PILOTAGE")
                        .content("{\"code\":\"pti-oiiq\",\"version\":1}"))
                .andExpect(status().isNotFound());
        mvc.perform(en(get("/api/plans-d-intervention/gabarits"), ailleurs, "ROLE_TS_PILOTAGE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.versions").isEmpty());
        mvc.perform(en(post("/api/plans-d-intervention/usagers/{usager}", usager(ici)), ici, "ROLE_TS_INTERVENANT")
                        .content("""
                                {"type":"%s","titre":"PTI","contenu":{"enVigueurLe":"2026-10-01","elements":[],
                                 "inscriptions":[{"section":"directives","inscriteLe":"2026-10-01","initiales":"JT",
                                   "valeurs":{"constat":"1","directive":"Pesée"}}]}}""".formatted(type)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString(
                        "« Constats de l'évaluation » est obligatoire")));
        mvc.perform(en(get("/api/plans-d-intervention/gabarits"), ici, "ROLE_TS_PILOTAGE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.versions.length()").value(1))
                .andExpect(jsonPath("$.activations[0].gabarit").value("pti-oiiq"));
        mvc.perform(en(put("/api/plans-d-intervention/gabarits/activations/{type}", type), ici, "ROLE_TS_PILOTAGE")
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gabarit").doesNotExist());
    }
}
