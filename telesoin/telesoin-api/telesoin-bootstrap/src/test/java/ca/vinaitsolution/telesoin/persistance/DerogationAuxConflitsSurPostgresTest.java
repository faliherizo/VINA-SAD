package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * US-585 (ADR-0184) — la dérogation à un conflit bloquant, de bout en bout sur la vraie base : refusée puis offerte
 * (422, {@code derogeable}), levée avec un motif, consignée avec sa gravité dans la table en ajout seul, relue telle
 * quelle, et nommée dans l'entrée de journal de l'acte — refus compris. Un rôle qui n'a pas la permission ne se la
 * voit pas offrir.
 */
@AutoConfigureMockMvc
@DisplayName("Dérogation tracée à un conflit d'assignation sur PostgreSQL (US-585)")
class DerogationAuxConflitsSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final ZoneId FUSEAU = ZoneId.of("America/Toronto");
    private static final String INTERVENANTE = "essai.derogation.intervenante";
    private static final String COLLEGUE = "essai.derogation.collegue";
    private static final String PILOTE = "essai.derogation.pilote";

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
            if (valeur.get("code").asText().equals(code)) {
                return valeur.get("id").asText();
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
    @DisplayName("refusée, offerte, levée avec un motif, consignée avec sa gravité et nommée au journal")
    void derogation() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID equipe = organiser(ici);
        LocalDate jour = LocalDate.now(FUSEAU).plusDays(7);
        Map<String, Object> commande = new HashMap<>(Map.of("equipe", equipe.toString(),
                "service", valeur(ici, "service-offert", "SOINS_INFIRMIERS"),
                "mode", valeur(ici, "mode-d-intervention", "RENCONTRE_INTERPROFESSIONNELLE"),
                "priorite", valeur(ici, "priorite-d-intervention", "REGULIERE"), "lieu", "CLSC de Gaspé",
                "dureeMinutes", 60, "fenetreDebut", "09:00", "fenetreFin", "11:00", "premierJour", jour.toString()));
        commande.put("competences", List.of(valeur(ici, "competence", "PERMIS_DE_CONDUIRE")));
        String occurrence = lire(pilote(post("/api/planification/interventions"), ici)
                .content(JSON.writeValueAsString(commande))).get("occurrences").get(0).get("identifiant").asText();
        String adresse = "/api/planification/occurrences/" + occurrence;
        Map<String, Object> assignation = new HashMap<>(Map.of("intervenants", List.of(INTERVENANTE),
                "toutesLesOccurrencesAVenir", false, "motifDAcceptation", "Seule infirmière de garde"));

        mvc.perform(pilote(post(adresse + "/assignation"), ici).content(JSON.writeValueAsString(assignation)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.derogeable").value(true))
                .andExpect(jsonPath("$.conflits[0].nature").value("COMPETENCE_MANQUANTE"));
        mvc.perform(comme(post(adresse + "/assignation"), ici, COLLEGUE, "ROLE_TS_INTERVENANT")
                        .content(JSON.writeValueAsString(assignation))).andExpect(status().isForbidden());

        assignation.put("derogation", true);
        mvc.perform(pilote(post(adresse + "/assignation"), ici).content(JSON.writeValueAsString(assignation)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avertissementsAcceptes[?(@.nature == 'COMPETENCE_MANQUANTE')].gravite")
                        .value("BLOCAGE"));
        assertThat(jdbc.queryForObject("select gravite from avertissement_accepte where etablissement = ? "
                + "and nature = 'COMPETENCE_MANQUANTE'", String.class, ici.code())).isEqualTo("BLOCAGE");
        JsonNode lue = lire(pilote(get(adresse), ici));
        assertThat(lue.get("participants").get(0).get("motifDAcceptation").asText())
                .isEqualTo("Seule infirmière de garde");
        assertThat(lue.get("participants").get(0).get("avertissementsAcceptes").toString())
                .contains("Bloquant — Compétence");
        List<String> precisions = jdbc.queryForList("select precision_de_l_acte from journal_utilisation "
                + "where etablissement = ? and acte = 'ASSIGNER_UNE_INTERVENTION' order by survenu_a", String.class,
                ici.code());
        String leve = INTERVENANTE + " COMPETENCE_MANQUANTE (BLOCAGE)";
        assertThat(precisions).as("le refus, puis la dérogation, nommés au journal")
                .anySatisfy(precision -> assertThat(precision).startsWith("Refus, conflits bloquants : ")
                        .contains(leve))
                .anySatisfy(precision -> assertThat(precision).startsWith("Dérogation, conflits levés : ")
                        .contains(leve));
    }
}
