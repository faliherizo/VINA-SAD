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
 * US-582 (ADR-0185) — compétences à échéance, de bout en bout sur la vraie base : reconnue avec sa date de validité,
 * échue au jour d'une visite elle lève l'avertissement « compétence échue », et le relevé des échéances la nomme, en
 * JSON comme en CSV, dans l'horizon demandé.
 */
@AutoConfigureMockMvc
@DisplayName("Compétences à échéance sur PostgreSQL (US-582)")
class CompetencesAEcheanceSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final ZoneId FUSEAU = ZoneId.of("America/Toronto");
    private static final String INTERVENANTE = "essai.echeance.intervenante";
    private static final String COLLEGUE = "essai.echeance.collegue";
    private static final String PILOTE = "essai.echeance.pilote";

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
    @DisplayName("reconnue avec sa date, échue à la visite : avertie; relevée en JSON et en CSV")
    void echeance() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID equipe = organiser(ici);
        LocalDate aujourdHui = LocalDate.now(FUSEAU);
        LocalDate jour = aujourdHui.plusDays(7);
        String permis = valeur(ici, "competence", "PERMIS_DE_CONDUIRE");
        mvc.perform(pilote(post("/api/planification/intervenants/" + INTERVENANTE + "/competences"), ici)
                        .content(JSON.writeValueAsString(Map.of("competence", permis,
                                "valideJusquau", aujourdHui.plusDays(3).toString()))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.competences[0].valideJusquau").value(aujourdHui.plusDays(3).toString()))
                .andExpect(jsonPath("$.competences[0].echue").value(false));

        Map<String, Object> commande = new HashMap<>(Map.of("equipe", equipe.toString(),
                "service", valeur(ici, "service-offert", "SOINS_INFIRMIERS"),
                "mode", valeur(ici, "mode-d-intervention", "RENCONTRE_INTERPROFESSIONNELLE"),
                "priorite", valeur(ici, "priorite-d-intervention", "REGULIERE"), "lieu", "CLSC de Gaspé",
                "dureeMinutes", 60, "fenetreDebut", "09:00", "fenetreFin", "11:00", "premierJour", jour.toString()));
        commande.put("competences", List.of(permis));
        String occurrence = lire(pilote(post("/api/planification/interventions"), ici)
                .content(JSON.writeValueAsString(commande))).get("occurrences").get(0).get("identifiant").asString();
        mvc.perform(pilote(post("/api/planification/occurrences/" + occurrence + "/assignation"), ici)
                        .content(JSON.writeValueAsString(Map.of("intervenants", List.of(INTERVENANTE),
                                "toutesLesOccurrencesAVenir", false))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.conflits[?(@.nature == 'COMPETENCE_ECHUE')].gravite").value("AVERTISSEMENT"));

        mvc.perform(pilote(get("/api/planification/competences/echeances").param("jours", "30"), ici))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.horizon").value(30))
                .andExpect(jsonPath("$.echeances[0].intervenant").value(INTERVENANTE))
                .andExpect(jsonPath("$.echeances[0].etat").value("A_ECHOIR"))
                .andExpect(jsonPath("$.echeances[0].jours").value(3));
        mvc.perform(pilote(get("/api/planification/competences/echeances"), ici))
                .andExpect(jsonPath("$.horizon").value(60));
        String csv = mvc.perform(pilote(get("/api/planification/competences/echeances/csv"), ici))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(csv).startsWith("intervenant,competence,valide_jusqu_au,etat,jours\r\n")
                .contains(INTERVENANTE + ",Permis de conduire valide," + aujourdHui.plusDays(3) + ",A_ECHOIR,3");
        mvc.perform(comme(get("/api/planification/competences/echeances"), ici, COLLEGUE, "ROLE_TS_INTERVENANT"))
                .andExpect(status().isForbidden());
        mvc.perform(pilote(get("/api/planification/competences/echeances").param("jours", "0"), ici))
                .andExpect(status().is4xxClientError());
    }
}
