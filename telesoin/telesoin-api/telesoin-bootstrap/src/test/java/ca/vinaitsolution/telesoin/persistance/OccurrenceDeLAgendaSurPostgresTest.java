package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * US-575 (maquette E09, Q-E01-2; ADR-0181, note 8) — une occurrence de l'agenda lue par son identifiant, de bout en
 * bout sur la vraie base : la participante et la coordination la lisent telle que l'agenda la montre; un intervenant
 * qui n'y participe pas, un autre établissement ou un identifiant malformé ne la trouvent pas; la lecture est
 * journalisée comme une consultation de l'agenda.
 */
@AutoConfigureMockMvc
@DisplayName("Une occurrence de l'agenda par son identifiant sur PostgreSQL (US-575, Q-E01-2)")
class OccurrenceDeLAgendaSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final ZoneId FUSEAU = ZoneId.of("America/Toronto");
    private static final String INTERVENANTE = "essai.occurrence.intervenante";
    private static final String COLLEGUE = "essai.occurrence.collegue";
    private static final String PILOTE = "essai.occurrence.pilote";

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;

    private static MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete,
                                                       IdentifiantEtablissement etablissement, String utilisateur,
                                                       String role) {
        return requete.header("X-Telesoin-Utilisateur", utilisateur)
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", role)
                .contentType(MediaType.APPLICATION_JSON);
    }

    private static MockHttpServletRequestBuilder pilote(MockHttpServletRequestBuilder requete,
                                                        IdentifiantEtablissement etablissement) {
        return comme(requete, etablissement, PILOTE, "ROLE_TS_PILOTAGE");
    }

    private JsonNode lire(MockHttpServletRequestBuilder requete) throws Exception {
        var reponse = mvc.perform(requete).andReturn().getResponse();
        String corps = reponse.getContentAsString(StandardCharsets.UTF_8);
        assertThat(reponse.getStatus()).as(corps).isBetween(200, 299);
        return JSON.readTree(corps);
    }

    private String valeur(IdentifiantEtablissement ici, String type, String code) throws Exception {
        for (JsonNode valeur : lire(pilote(get("/api/referentiels/" + type), ici))) {
            if (valeur.get("code").asString().equals(code)) {
                return valeur.get("id").asString();
            }
        }
        throw new AssertionError("valeur absente des semences : " + type + "/" + code);
    }

    private UUID organiser(IdentifiantEtablissement ici) throws Exception {
        UUID equipe = UUID.randomUUID();
        jdbc.update("insert into equipe (identifiant, etablissement, code_point_de_service, libelle, active) "
                + "values (?, ?, 'CLSC', 'Soutien à domicile', true)", equipe, ici.code());
        for (String membre : List.of(INTERVENANTE, COLLEGUE, PILOTE)) {
            jdbc.update("insert into equipe_membre (equipe_id, identifiant_utilisateur) values (?, ?)", equipe, membre);
        }
        List<Map<String, Object>> quarts = new ArrayList<>();
        for (String jour : List.of("MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY")) {
            quarts.add(Map.of("jour", jour, "debut", "08:00", "fin", "16:00", "pauses", List.of()));
        }
        mvc.perform(pilote(post("/api/horaires/intervenants/" + INTERVENANTE + "/versions"), ici)
                        .content(JSON.writeValueAsString(Map.of("dateEffet", LocalDate.now(FUSEAU).toString(),
                                "quarts", quarts, "secteurs", List.of()))))
                .andExpect(status().isCreated());
        return equipe;
    }

    @Test
    @DisplayName("lue par la participante et la coordination, telle que l'agenda la montre; introuvable ailleurs")
    void occurrenceParSonIdentifiant() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID equipe = organiser(ici);
        LocalDate jour = LocalDate.now(FUSEAU).plusDays(7);
        Map<String, Object> commande = new HashMap<>(Map.of("equipe", equipe.toString(),
                "service", valeur(ici, "service-offert", "SOINS_INFIRMIERS"),
                "mode", valeur(ici, "mode-d-intervention", "RENCONTRE_INTERPROFESSIONNELLE"),
                "priorite", valeur(ici, "priorite-d-intervention", "REGULIERE"), "lieu", "CLSC de Gaspé",
                "dureeMinutes", 60, "fenetreDebut", "13:00", "fenetreFin", "15:00", "premierJour", jour.toString()));
        String occurrence = lire(pilote(post("/api/planification/interventions"), ici)
                .content(JSON.writeValueAsString(commande))).get("occurrences").get(0).get("identifiant").asString();
        String adresse = "/api/planification/occurrences/" + occurrence;

        mvc.perform(pilote(get(adresse), ici)).andExpect(status().isOk())
                .andExpect(jsonPath("$.identifiant").value(occurrence))
                .andExpect(jsonPath("$.jour").value(jour.toString()))
                .andExpect(jsonPath("$.debut").value("13:00"))
                .andExpect(jsonPath("$.equipe.id").value(equipe.toString()))
                .andExpect(jsonPath("$.participants").isEmpty());
        mvc.perform(comme(get(adresse), ici, INTERVENANTE, "ROLE_TS_INTERVENANT")).andExpect(status().isNotFound());

        mvc.perform(pilote(post(adresse + "/assignation"), ici).content(JSON.writeValueAsString(Map.of(
                "intervenants", List.of(INTERVENANTE), "toutesLesOccurrencesAVenir", false,
                "motifDAcceptation", "Compte fédéré")))).andExpect(status().isOk());
        JsonNode lue = lire(comme(get(adresse), ici, INTERVENANTE, "ROLE_TS_INTERVENANT"));
        JsonNode dansLAgenda = lire(comme(get("/api/planification/agenda").param("vue", "JOUR")
                .param("jour", jour.toString()), ici, INTERVENANTE, "ROLE_TS_INTERVENANT"))
                .get("jours").get(0).get("occurrences").get(0);
        assertThat(lue).as("la même vue que l'agenda").isEqualTo(dansLAgenda);
        assertThat(lue.has("usager")).as("une rencontre sans usager").isFalse();
        mvc.perform(comme(get(adresse), ici, COLLEGUE, "ROLE_TS_INTERVENANT")).andExpect(status().isNotFound());

        IdentifiantEtablissement ailleurs = nouvelEtablissement();
        mvc.perform(pilote(get(adresse), ailleurs)).andExpect(status().isNotFound());
        mvc.perform(pilote(get("/api/planification/occurrences/pas-un-identifiant"), ici))
                .andExpect(status().isNotFound());
        mvc.perform(comme(get(adresse), ici, "essai.parc", "ROLE_TS_PARC")).andExpect(status().isForbidden());
        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where etablissement = ? "
                + "and acte = 'CONSULTER_L_AGENDA'", Long.class, ici.code()))
                .as("chaque lecture est journalisée, refus compris").isGreaterThanOrEqualTo(6);
    }
}
