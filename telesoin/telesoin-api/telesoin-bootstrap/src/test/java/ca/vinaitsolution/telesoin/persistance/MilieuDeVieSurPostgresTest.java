package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.application.usager.ContratDuDepotDesMilieuxDeVie;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.DepotMilieuxDeVie;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashMap;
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
 * Addenda 1, Q15 (ADR-0172, Liquibase 210), sur la vraie base : le contrat du dépôt des milieux de vie commun au double
 * en mémoire; un déménagement en RPA déclaré au dossier, chez une ressource du répertoire, relu avec son historique;
 * la planification qui en tire le lieu d'intervention par défaut; l'ajout seul tenu par la base; rien qui franchisse
 * l'établissement; les lectures et déclarations journalisées.
 */
@AutoConfigureMockMvc
@DisplayName("Milieu de vie au dossier sur PostgreSQL (addenda 1, Q15; ADR-0172)")
class MilieuDeVieSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final AtomicInteger NAMS = new AtomicInteger();
    private static final ZoneId FUSEAU = ZoneId.of("America/Toronto");

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private DepotMilieuxDeVie depot;

    @Nested
    @DisplayName("Contrat du dépôt des milieux de vie")
    class Contrat extends ContratDuDepotDesMilieuxDeVie {

        @Override
        protected DepotMilieuxDeVie depot() {
            return depot;
        }

        @Override
        protected IdentifiantEtablissement etablissement() {
            return nouvelEtablissement();
        }

        @Override
        protected IdentifiantUsager usager(IdentifiantEtablissement etablissement) {
            return new IdentifiantUsager(UUID.randomUUID());
        }

        @Override
        protected IdentifiantValeur type(IdentifiantEtablissement etablissement) {
            UUID id = UUID.randomUUID();
            jdbc.update("insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif) "
                    + "values (?, ?, 'milieu-de-vie', ?, null, 99, true)", id, etablissement.code(),
                    "CONTRAT-" + id.toString().substring(0, 8).toUpperCase());
            return new IdentifiantValeur(id);
        }
    }

    private static MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete,
                                                      IdentifiantEtablissement etablissement, String role) {
        return requete.header("X-Telesoin-Utilisateur", "essai." + role.toLowerCase())
                .header("X-Telesoin-Etablissement", etablissement.code()).header("X-Telesoin-Roles", role)
                .contentType(MediaType.APPLICATION_JSON);
    }

    private static String nam() {
        int rang = NAMS.getAndIncrement();
        String debut = "MILV4002%02d%d".formatted(1 + rang % 28, rang / 28 % 10);
        return IntStream.rangeClosed(0, 9).mapToObj(chiffre -> debut + chiffre)
                .filter(NumeroAssuranceMaladie::estValide).findFirst().orElseThrow();
    }

    private JsonNode lire(MockHttpServletRequestBuilder requete) throws Exception {
        var reponse = mvc.perform(requete).andReturn().getResponse();
        String corps = reponse.getContentAsString(StandardCharsets.UTF_8);
        assertThat(reponse.getStatus()).as(corps).isBetween(200, 299);
        return JSON.readTree(corps);
    }

    private String valeur(IdentifiantEtablissement ici, String type, String code) throws Exception {
        for (JsonNode valeur : lire(comme(get("/api/referentiels/" + type), ici, "ROLE_TS_PILOTAGE"))) {
            if (valeur.get("code").asString().equals(code)) {
                return valeur.get("id").asString();
            }
        }
        throw new AssertionError("valeur absente des semences : " + type + "/" + code);
    }

    private String usager(IdentifiantEtablissement ici) throws Exception {
        return lire(comme(post("/api/registre-usagers"), ici, "ROLE_TS_INSCRIPTION")
                .content(JSON.writeValueAsString(Map.of("nam", nam(), "nom", "Tremblay", "prenom", "Louise",
                        "dateDeNaissance", "1948-03-12", "telephone", "418-555-0148")))).get("identifiant").asString();
    }

    /** Une RPA au répertoire des partenaires, active, avec son adresse (Liquibase 092). */
    private UUID residence(IdentifiantEtablissement ici) throws Exception {
        LocalDateTime le = LocalDateTime.of(2026, 10, 1, 14, 0);
        UUID partenaire = UUID.randomUUID();
        jdbc.update("insert into partenaire (identifiant, etablissement, inscrit_par, inscrit_le) values (?, ?, ?, ?)",
                partenaire, ici.code(), "essai.pilote", le);
        UUID version = UUID.randomUUID();
        jdbc.update("insert into partenaire_version (identifiant, partenaire_id, etablissement, numero, nom, "
                + "type_valeur_id, adresse, telephone, statut, auteur, inscrite_le) values (?, ?, ?, 1, "
                + "'Résidence des Pins', ?, '300, boulevard de Gaspé, Gaspé', '418-555-0101', 'ACTIF', ?, ?)",
                version, partenaire, ici.code(), UUID.fromString(valeur(ici, "type-de-partenaire", "RPA")),
                "essai.pilote", le);
        jdbc.update("insert into partenaire_version_territoire (identifiant, version_id, etablissement, territoire) "
                + "values (?, ?, ?, 'GASPE')", UUID.randomUUID(), version, ici.code());
        jdbc.update("insert into partenaire_version_service (identifiant, version_id, etablissement, service_valeur_id) "
                + "values (?, ?, ?, ?)", UUID.randomUUID(), version, ici.code(),
                UUID.fromString(valeur(ici, "service-offert", "SOINS_INFIRMIERS")));
        jdbc.update("insert into partenaire_version_responsable (identifiant, version_id, etablissement, rang, nom, "
                + "courriel) values (?, ?, ?, 1, 'Julie Cyr', 'julie@pins.ca')", UUID.randomUUID(), version, ici.code());
        return partenaire;
    }

    private String declaration(IdentifiantEtablissement ici, String type, UUID ressource, String adresse,
                               LocalDate depuis) throws Exception {
        Map<String, Object> corps = new HashMap<>();
        corps.put("type", valeur(ici, "milieu-de-vie", type));
        corps.put("ressource", ressource == null ? null : ressource.toString());
        corps.put("adresse", adresse);
        corps.put("depuis", depuis.toString());
        return JSON.writeValueAsString(corps);
    }

    @Test
    @DisplayName("Q15 — un déménagement en RPA déclaré au dossier, relu avec son historique, lu par la planification")
    void demenagementEtLieuParDefaut() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String louise = usager(ici);
        UUID pins = residence(ici);
        LocalDate aujourdHui = LocalDate.now(FUSEAU);
        String adresse = "/api/registre-usagers/" + louise + "/milieux-de-vie";

        mvc.perform(comme(get(adresse), ici, "ROLE_TS_INTERVENANT")).andExpect(status().isOk())
                .andExpect(jsonPath("$.enVigueur").doesNotExist())
                .andExpect(jsonPath("$.ressources[0].nom").value("Résidence des Pins"));
        mvc.perform(comme(post(adresse), ici, "ROLE_TS_INTERVENANT").content(declaration(ici, "DOMICILE", null,
                        "12, rue des Érables, Gaspé", aujourdHui.minusMonths(6)))).andExpect(status().isCreated());
        mvc.perform(comme(post(adresse), ici, "ROLE_TS_INSCRIPTION").content(declaration(ici, "RPA", pins, null,
                        aujourdHui))).andExpect(status().isCreated())
                .andExpect(jsonPath("$.enVigueur.milieu").value("Résidence privée pour aînés (RPA) — Résidence des Pins"))
                .andExpect(jsonPath("$.enVigueur.adresse").value("300, boulevard de Gaspé, Gaspé"))
                .andExpect(jsonPath("$.periodes[1].jusquAu").value(aujourdHui.minusDays(1).toString()));

        JsonNode lieu = lire(comme(get("/api/planification/usagers/" + louise + "/lieu-par-defaut?jour="
                + aujourdHui.minusDays(1)), ici, "ROLE_TS_PILOTAGE"));
        assertThat(lieu.get("adresse").asString()).isEqualTo("12, rue des Érables, Gaspé");
        assertThat(lieu.get("milieu").asString()).isEqualTo("Domicile");
        assertThat(lire(comme(get("/api/planification/usagers/" + louise + "/lieu-par-defaut"), ici,
                "ROLE_TS_PILOTAGE")).get("adresse").asString()).isEqualTo("300, boulevard de Gaspé, Gaspé");

        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where etablissement = ? and acte = "
                + "'DECLARER_UN_MILIEU_DE_VIE' and usager_id = ? and reussi", Long.class, ici.code(),
                UUID.fromString(louise))).isEqualTo(2);
        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where etablissement = ? and acte = "
                + "'CONSULTER_LE_MILIEU_DE_VIE' and reussi", Long.class, ici.code())).isEqualTo(3);
    }

    @Test
    @DisplayName("Q15 — la base refuse de réécrire ou d'effacer une déclaration; la table est cloisonnée et décrite")
    void ajoutSeulEtCloisonnement() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String louise = usager(ici);
        String adresse = "/api/registre-usagers/" + louise + "/milieux-de-vie";
        mvc.perform(comme(post(adresse), ici, "ROLE_TS_INTERVENANT").content(declaration(ici, "DOMICILE", null,
                "12, rue des Érables", LocalDate.of(2026, 1, 5)))).andExpect(status().isCreated());

        assertThatThrownBy(() -> jdbc.update("update milieu_de_vie set adresse = 'x' where usager_id = ?",
                UUID.fromString(louise))).isInstanceOf(DataAccessException.class).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("delete from milieu_de_vie where usager_id = ?", UUID.fromString(louise)))
                .isInstanceOf(DataAccessException.class);
        assertThat(jdbc.queryForObject("select relrowsecurity from pg_class where relname = 'milieu_de_vie'",
                Boolean.class)).isTrue();
        assertThat(jdbc.queryForObject("select count(*) from pg_attribute a join pg_class c on c.oid = a.attrelid "
                + "where c.relname = 'milieu_de_vie' and a.attnum > 0 and not a.attisdropped "
                + "and col_description(c.oid, a.attnum) is null", Long.class)).as("colonnes sans commentaire").isZero();

        IdentifiantEtablissement ailleurs = nouvelEtablissement();
        mvc.perform(comme(get(adresse), ailleurs, "ROLE_TS_INTERVENANT")).andExpect(status().isNotFound());
        mvc.perform(comme(get("/api/planification/usagers/" + louise + "/lieu-par-defaut"), ailleurs,
                "ROLE_TS_PILOTAGE")).andExpect(status().isNotFound());
        mvc.perform(comme(get(adresse), ici, "ROLE_TS_USAGER")).andExpect(status().isForbidden());
        mvc.perform(comme(post(adresse), ici, "ROLE_TS_PILOTAGE").content(declaration(ici, "DOMICILE", null, "x",
                LocalDate.of(2026, 2, 1)))).andExpect(status().isForbidden());
    }
}
