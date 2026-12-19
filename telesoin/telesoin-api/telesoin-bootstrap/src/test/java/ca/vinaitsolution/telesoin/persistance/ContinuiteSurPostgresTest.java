package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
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
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Lot E3 — critères 2.7 et 5.5 du Devis (ADR-0044), de bout en bout sur la vraie base : une série assignée à
 * une intervenante, qui est remplacée sur cette occurrence et les suivantes, avec un motif du référentiel. Le
 * retrait s'inscrit en ajout seul; l'agenda de l'équipe relu ne la montre plus, et montre la remplaçante.
 */
@AutoConfigureMockMvc
@DisplayName("Remplacement d'une intervenante sur PostgreSQL (critères 2.7, 5.5)")
class ContinuiteSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final ZoneId FUSEAU = ZoneId.of("America/Toronto");
    private static final String INTERVENANTE = "essai.continuite.intervenante";
    private static final String REMPLACANTE = "essai.continuite.remplacante";
    private static final String PILOTE = "essai.continuite.pilote";

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;

    private static MockHttpServletRequestBuilder pilote(MockHttpServletRequestBuilder requete,
                                                        IdentifiantEtablissement etablissement) {
        return requete.header("X-Telesoin-Utilisateur", PILOTE)
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", "ROLE_TS_PILOTAGE")
                .contentType(MediaType.APPLICATION_JSON);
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

    private UUID organiser(IdentifiantEtablissement ici, String competence) throws Exception {
        UUID equipe = UUID.randomUUID();
        jdbc.update("insert into equipe (identifiant, etablissement, code_point_de_service, libelle, active) "
                + "values (?, ?, 'CLSC', 'Soutien à domicile', true)", equipe, ici.code());
        List<Map<String, Object>> quarts = new ArrayList<>();
        for (String jour : List.of("MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY")) {
            quarts.add(Map.of("jour", jour, "debut", "08:00", "fin", "16:00", "pauses", List.of()));
        }
        for (String membre : List.of(INTERVENANTE, REMPLACANTE, PILOTE)) {
            jdbc.update("insert into equipe_membre (equipe_id, identifiant_utilisateur) values (?, ?)", equipe, membre);
        }
        for (String intervenant : List.of(INTERVENANTE, REMPLACANTE)) {
            mvc.perform(pilote(post("/api/horaires/intervenants/" + intervenant + "/versions"), ici)
                            .content(JSON.writeValueAsString(Map.of("dateEffet", LocalDate.now(FUSEAU).toString(),
                                    "quarts", quarts, "secteurs", List.of()))))
                    .andExpect(status().isCreated());
            lire(pilote(post("/api/planification/intervenants/" + intervenant + "/competences"), ici)
                    .content(JSON.writeValueAsString(Map.of("competence", competence))));
        }
        return equipe;
    }

    @Test
    @DisplayName("2.7, 5.5 — remplacée sur la série, l'intervenante quitte l'agenda; le retrait reste, en ajout seul")
    void remplacementSurLaSerie() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String permis = valeur(ici, "competence", "PERMIS_DE_CONDUIRE");
        UUID equipe = organiser(ici, permis);
        String louise = lire(post("/api/registre-usagers").header("X-Telesoin-Utilisateur", "essai.inscription")
                .header("X-Telesoin-Etablissement", ici.code()).header("X-Telesoin-Roles", "ROLE_TS_INSCRIPTION")
                .contentType(MediaType.APPLICATION_JSON).content(JSON.writeValueAsString(Map.of("nam", nam(), "nom", "Tremblay", "prenom", "Louise",
                        "dateDeNaissance", "1948-03-12", "telephone", "418-555-0148")))).get("identifiant").asString();
        LocalDate jour = LocalDate.now(FUSEAU).plusDays(7);
        Map<String, Object> commande = new HashMap<>(Map.of("equipe", equipe.toString(), "usager", louise,
                "service", valeur(ici, "service-offert", "SOINS_INFIRMIERS"),
                "mode", valeur(ici, "mode-d-intervention", "VISITE_A_DOMICILE"),
                "priorite", valeur(ici, "priorite-d-intervention", "PRIORITAIRE"), "lieu", "12, rue des Érables",
                "dureeMinutes", 45, "fenetreDebut", "09:00", "fenetreFin", "11:00", "premierJour", jour.toString()));
        commande.put("recurrence", Map.of("frequence", "QUOTIDIENNE", "intervalle", 7, "nombre", 2));
        commande.put("competences", List.of(permis));
        JsonNode serie = lire(pilote(post("/api/planification/interventions"), ici)
                .content(JSON.writeValueAsString(commande)));
        String premiere = serie.get("occurrences").get(0).get("identifiant").asString();
        lire(pilote(post("/api/planification/occurrences/" + premiere + "/assignation"), ici)
                .content(JSON.writeValueAsString(Map.of("intervenants", List.of(INTERVENANTE),
                        "toutesLesOccurrencesAVenir", true, "motifDAcceptation", "Compte fédéré"))));

        JsonNode remplacee = lire(pilote(post("/api/planification/occurrences/" + premiere + "/remplacement"), ici)
                .content(JSON.writeValueAsString(Map.of("sortant", INTERVENANTE, "entrant", REMPLACANTE,
                        "motif", valeur(ici, "motif-de-transfert", "ABSENCE_DE_L_INTERVENANT"),
                        "precision", "Congé de maladie", "toutesLesOccurrencesAVenir", true,
                        "motifDAcceptation", "Compte fédéré"))));
        assertThat(remplacee.get("occurrences")).hasSize(2);

        for (int semaine = 0; semaine < 2; semaine++) {
            JsonNode agenda = lire(pilote(get("/api/planification/equipes/" + equipe + "/agenda")
                    .param("vue", "JOUR").param("jour", jour.plusDays(7L * semaine).toString()), ici));
            JsonNode lue = agenda.get("jours").get(0).get("occurrences").get(0);
            assertThat(lue.get("participants").findValuesAsString("intervenant")).containsExactly(REMPLACANTE);
        }
        assertThat(jdbc.queryForList("select precision_motif from retrait_participant where etablissement = ? "
                + "and intervenant = ? and remplacant = ?", String.class, ici.code(), INTERVENANTE, REMPLACANTE))
                .containsExactly("Congé de maladie", "Congé de maladie");
        assertThatThrownBy(() -> jdbc.update("update retrait_participant set precision_motif = 'réécrit' "
                + "where etablissement = ?", ici.code())).hasMessageContaining("ajout seul");
        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where etablissement = ? and acte = "
                + "'REMPLACER_UN_INTERVENANT'", Long.class, ici.code())).isEqualTo(1L);

        IdentifiantEtablissement ailleurs = nouvelEtablissement();
        mvc.perform(pilote(post("/api/planification/occurrences/" + premiere + "/remplacement"), ailleurs)
                        .content(JSON.writeValueAsString(Map.of("sortant", REMPLACANTE, "entrant", INTERVENANTE,
                                "motif", UUID.randomUUID().toString(), "toutesLesOccurrencesAVenir", false))))
                .andExpect(status().isNotFound());
    }

    /** Un NAM valide et propre à l'essai : la base refuse deux usagers au même NAM. */
    private static String nam() {
        String debut = "CONT%02d%02d%02d".formatted(ThreadLocalRandom.current().nextInt(50, 100),
                ThreadLocalRandom.current().nextInt(1, 13), ThreadLocalRandom.current().nextInt(1, 29));
        return IntStream.rangeClosed(0, 99).mapToObj(fin -> debut + "%02d".formatted(fin))
                .filter(NumeroAssuranceMaladie::estValide).findFirst().orElseThrow();
    }
}
