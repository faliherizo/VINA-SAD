package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
 * US-583 (ADR-0185) — règles de travail, de bout en bout sur la vraie base : le seuil fixé par l'administration dans
 * les paramètres du module « planification », un écart signalé à l'assignation qui dit la règle et de combien,
 * accepté avec un motif et consigné avec ses écarts, relu tel quel.
 */
@AutoConfigureMockMvc
@DisplayName("Règles de travail sur PostgreSQL (US-583)")
class ReglesDeTravailSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final ZoneId FUSEAU = ZoneId.of("America/Toronto");
    private static final String INTERVENANTE = "essai.travail.intervenante";
    private static final String COLLEGUE = "essai.travail.collegue";
    private static final String PILOTE = "essai.travail.pilote";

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

    private String visite(IdentifiantEtablissement ici, UUID equipe, LocalDate jour, String debut, String fin)
            throws Exception {
        Map<String, Object> commande = new HashMap<>(Map.of("equipe", equipe.toString(),
                "service", valeur(ici, "service-offert", "SOINS_INFIRMIERS"),
                "mode", valeur(ici, "mode-d-intervention", "RENCONTRE_INTERPROFESSIONNELLE"),
                "priorite", valeur(ici, "priorite-d-intervention", "REGULIERE"), "lieu", "CLSC de Gaspé",
                "dureeMinutes", 60, "fenetreDebut", debut, "fenetreFin", fin, "premierJour", jour.toString()));
        return lire(pilote(post("/api/planification/interventions"), ici).content(JSON.writeValueAsString(commande)))
                .get("occurrences").get(0).get("identifiant").asString();
    }

    private MockHttpServletRequestBuilder assigner(IdentifiantEtablissement ici, String occurrence, String motif)
            throws Exception {
        Map<String, Object> commande = new HashMap<>(Map.of("intervenants", List.of(INTERVENANTE),
                "toutesLesOccurrencesAVenir", false));
        if (motif != null) {
            commande.put("motifDAcceptation", motif);
        }
        return pilote(post("/api/planification/occurrences/" + occurrence + "/assignation"), ici)
                .content(JSON.writeValueAsString(commande));
    }

    @Test
    @DisplayName("le seuil de l'établissement, l'écart signalé en clair, accepté et consigné avec ses écarts")
    void reglesDeTravail() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID equipe = organiser(ici);
        LocalDate jour = LocalDate.now(FUSEAU).plusDays(7);
        mvc.perform(comme(put("/api/administration/parametres/planification/regleHeuresMaximalesParJour"), ici,
                "admin", "ROLE_TS_ADMINISTRATION").content("{\"valeur\":\"1\"}")).andExpect(status().isOk());
        String matin = visite(ici, equipe, jour, "09:00", "11:00");
        lire(assigner(ici, matin, "Compte local"));
        String apresMidi = visite(ici, equipe, jour, "13:00", "15:00");

        mvc.perform(assigner(ici, apresMidi, null)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.conflits[?(@.nature == 'REGLE_DE_TRAVAIL')].detail")
                        .value("2 h prévues le " + jour + ", maximum 1 h par jour : dépassement de 1 h"));
        lire(assigner(ici, apresMidi, "Remplacement imprévu"));
        assertThat(jdbc.queryForObject("select ecarts from avertissement_accepte where etablissement = ? "
                + "and nature = 'REGLE_DE_TRAVAIL'", String.class, ici.code()))
                .isEqualTo("HEURES_PAR_JOUR|60|120|" + jour);
        JsonNode lue = lire(pilote(get("/api/planification/occurrences/" + apresMidi), ici));
        assertThat(lue.get("participants").get(0).get("avertissementsAcceptes").toString())
                .contains("Règle de travail franchie : 2 h prévues le " + jour);
    }
}
