package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.application.usager.ContratDuDepotDesHeuresAutorisees;
import ca.vinaitsolution.telesoin.domain.interfacage.SourcesICLSC;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.DepotAutorisationsDHeures;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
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
 * Addenda 1, Q27 et Q37 (ADR-0174, Liquibase 214), sur la vraie base : le contrat du dépôt des heures autorisées
 * commun au double en mémoire; une autorisation CES/AAD inscrite au dossier puis remplacée, relue avec son historique;
 * l'ajout seul et le remplacement unique tenus par la base; rien qui franchisse l'établissement; les lectures et
 * inscriptions journalisées; et, explicitement, aucune heure effectuée reçue ni versée à I-CLSC.
 */
@AutoConfigureMockMvc
@DisplayName("Heures autorisées CES/AAD au dossier sur PostgreSQL (addenda 1, Q27; ADR-0174)")
class HeuresAutoriseesSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final AtomicInteger NAMS = new AtomicInteger();
    private static final ZoneId FUSEAU = ZoneId.of("America/Toronto");

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private DepotAutorisationsDHeures depot;
    @Autowired private SourcesICLSC sourcesICLSC;

    @Nested
    @DisplayName("Contrat du dépôt des heures autorisées")
    class Contrat extends ContratDuDepotDesHeuresAutorisees {

        @Override
        protected DepotAutorisationsDHeures depot() {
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
        protected IdentifiantValeur service(IdentifiantEtablissement etablissement) {
            UUID id = UUID.randomUUID();
            jdbc.update("insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif) "
                    + "values (?, ?, 'service-offert', ?, null, 99, true)", id, etablissement.code(),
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
        String debut = "HEUA4003%02d%d".formatted(1 + rang % 28, rang / 28 % 10);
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

    /** L'usagère, porteuse d'un identifiant I-CLSC : la transmission à I-CLSC la retiendrait (ADR-0170). */
    private String usagere(IdentifiantEtablissement ici) throws Exception {
        String usager = lire(comme(post("/api/registre-usagers"), ici, "ROLE_TS_INSCRIPTION")
                .content(JSON.writeValueAsString(Map.of("nam", nam(), "nom", "Tremblay", "prenom", "Louise",
                        "dateDeNaissance", "1948-03-12", "telephone", "418-555-0148")))).get("identifiant").asString();
        lire(comme(put("/api/registre-usagers/{id}/fiche", usager), ici, "ROLE_TS_INTERVENANT")
                .content(JSON.writeValueAsString(Map.of("version", 0, "identifiantsSources", List.of(Map.of(
                        "systeme", valeur(ici, "systeme-source", "ICLSC"), "valeur", "ICLSC-559"))))));
        return usager;
    }

    private String autorisation(IdentifiantEtablissement ici, String heures, LocalDate du, String remplace)
            throws Exception {
        Map<String, Object> corps = new HashMap<>();
        corps.put("heures", heures);
        corps.put("periodicite", "SEMAINE");
        corps.put("service", valeur(ici, "service-offert", "SOINS_INFIRMIERS"));
        corps.put("besoins", "Aide au bain");
        corps.put("du", du.toString());
        corps.put("decideeLe", du.minusDays(3).toString());
        corps.put("reference", "D-2026-118");
        corps.put("remplace", remplace);
        // Q27 : des heures effectuées glissées dans la requête ne sont ni lues ni conservées.
        corps.put("heuresEffectuees", 99);
        return JSON.writeValueAsString(corps);
    }

    @Test
    @DisplayName("Q27 — 12 h/semaine inscrites puis remplacées par 15 h, relues avec l'historique, journalisées")
    void autorisationEtRemplacement() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String louise = usagere(ici);
        LocalDate aujourdHui = LocalDate.now(FUSEAU);
        String adresse = "/api/registre-usagers/" + louise + "/heures-autorisees";

        mvc.perform(comme(get(adresse), ici, "ROLE_TS_PILOTAGE")).andExpect(status().isOk())
                .andExpect(jsonPath("$.enVigueur").isEmpty());
        JsonNode premiere = lire(comme(post(adresse), ici, "ROLE_TS_INTERVENANT")
                .content(autorisation(ici, "12", aujourdHui.minusMonths(2), null)));
        String ancienne = premiere.get("enVigueur").get(0).get("identifiant").asString();
        mvc.perform(comme(post(adresse), ici, "ROLE_TS_INSCRIPTION")
                        .content(autorisation(ici, "15", aujourdHui, ancienne))).andExpect(status().isCreated())
                .andExpect(jsonPath("$.enVigueur.length()").value(1))
                .andExpect(jsonPath("$.enVigueur[0].heures").value(15.0))
                .andExpect(jsonPath("$.enVigueur[0].service.code").value("SOINS_INFIRMIERS"))
                .andExpect(jsonPath("$.enVigueur[0].remplace").value(ancienne))
                .andExpect(jsonPath("$.historique[1].etat").value("REMPLACEE"))
                .andExpect(jsonPath("$.historique[1].heures").value(12.0));

        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where etablissement = ? and acte = "
                + "'AUTORISER_DES_HEURES' and usager_id = ? and reussi", Long.class, ici.code(),
                UUID.fromString(louise))).isEqualTo(2);
        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where etablissement = ? and acte = "
                + "'CONSULTER_LES_HEURES_AUTORISEES' and reussi", Long.class, ici.code())).isEqualTo(1);
    }

    @Test
    @DisplayName("Q27 — aucune heure effectuée n'est reçue ni conservée, et rien n'en part vers I-CLSC")
    void niImporteesNiVerseesAICLSC() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String louise = usagere(ici);
        String adresse = "/api/registre-usagers/" + louise + "/heures-autorisees";
        String reponse = mvc.perform(comme(post(adresse), ici, "ROLE_TS_INTERVENANT")
                        .content(autorisation(ici, "12", LocalDate.now(FUSEAU), null))).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat(reponse).doesNotContain("ffectu");
        assertThat(jdbc.queryForList("select column_name from information_schema.columns where table_name = "
                + "'heures_autorisees'", String.class)).isNotEmpty().noneMatch(colonne -> colonne.contains("effectu"));
        assertThat(sourcesICLSC.enAttente(ici, 100)).as("aucune statistique I-CLSC née d'une autorisation d'heures")
                .isEmpty();
        assertThat(jdbc.queryForObject("select count(*) from message_d_interface where etablissement = ?", Long.class,
                ici.code())).as("rien au journal d'interface").isZero();
    }

    @Test
    @DisplayName("Q27 — la base refuse de réécrire, d'effacer ou de remplacer deux fois; la table est cloisonnée et décrite")
    void ajoutSeulEtCloisonnement() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String louise = usagere(ici);
        String adresse = "/api/registre-usagers/" + louise + "/heures-autorisees";
        String ancienne = lire(comme(post(adresse), ici, "ROLE_TS_INTERVENANT")
                .content(autorisation(ici, "12", LocalDate.of(2026, 1, 5), null))).get("enVigueur").get(0)
                .get("identifiant").asString();
        mvc.perform(comme(post(adresse), ici, "ROLE_TS_INTERVENANT")
                .content(autorisation(ici, "15", LocalDate.of(2026, 3, 1), ancienne))).andExpect(status().isCreated());

        mvc.perform(comme(post(adresse), ici, "ROLE_TS_INTERVENANT")
                        .content(autorisation(ici, "16", LocalDate.of(2026, 4, 1), ancienne)))
                .andExpect(status().isUnprocessableEntity());
        assertThatThrownBy(() -> jdbc.update("update heures_autorisees set heures = 1 where usager_id = ?",
                UUID.fromString(louise))).isInstanceOf(DataAccessException.class).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("delete from heures_autorisees where usager_id = ?",
                UUID.fromString(louise))).isInstanceOf(DataAccessException.class);
        assertThat(jdbc.queryForObject("select relrowsecurity from pg_class where relname = 'heures_autorisees' "
                + "and relnamespace = 'public'::regnamespace",
                Boolean.class)).isTrue();
        assertThat(jdbc.queryForObject("select count(*) from pg_attribute a join pg_class c on c.oid = a.attrelid "
                + "where c.relname = 'heures_autorisees' and c.relnamespace = 'public'::regnamespace and a.attnum > 0 and not a.attisdropped "
                + "and col_description(c.oid, a.attnum) is null", Long.class)).as("colonnes sans commentaire").isZero();

        IdentifiantEtablissement ailleurs = nouvelEtablissement();
        mvc.perform(comme(get(adresse), ailleurs, "ROLE_TS_INTERVENANT")).andExpect(status().isNotFound());
        mvc.perform(comme(get(adresse), ici, "ROLE_TS_USAGER")).andExpect(status().isForbidden());
        mvc.perform(comme(post(adresse), ici, "ROLE_TS_PILOTAGE")
                .content(autorisation(ici, "12", LocalDate.of(2026, 2, 1), null))).andExpect(status().isForbidden());
    }
}
