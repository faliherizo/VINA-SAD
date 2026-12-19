package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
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
 * Lot E4 — critères 5.9 et 5.10 du Devis, de bout en bout sur la vraie base (ADR-0045) : la visite d'hier,
 * planifiée et confirmée rendue, fait la charge de travail de l'intervenante, planifié contre réalisé; un usager
 * lui est attribué, puis l'attribution prend fin; la charge de cas le compte puis ne le compte plus; la base
 * refuse toute réécriture.
 */
@AutoConfigureMockMvc
@DisplayName("Charges de travail et de cas sur PostgreSQL (critères 5.9, 5.10)")
class ChargesSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final ZoneId FUSEAU = ZoneId.of("America/Toronto");
    private static final String INTERVENANTE = "essai.charges.intervenante";
    private static final String PILOTE = "essai.charges.pilote";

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

    private UUID valeur(IdentifiantEtablissement ici, String type, String code) throws Exception {
        for (JsonNode valeur : lire(pilote(get("/api/referentiels/" + type), ici))) {
            if (valeur.get("code").asString().equals(code)) {
                return UUID.fromString(valeur.get("id").asString());
            }
        }
        throw new AssertionError("valeur absente des semences : " + type + "/" + code);
    }

    private UUID usager(IdentifiantEtablissement ici) throws Exception {
        return UUID.fromString(lire(comme(post("/api/registre-usagers"), ici, "essai.inscription",
                "ROLE_TS_INSCRIPTION").content(JSON.writeValueAsString(Map.of("nam", nam(), "nom", "Tremblay",
                "prenom", "Louise", "dateDeNaissance", "1948-03-12", "telephone", "418-555-0148"))))
                .get("identifiant").asString());
    }

    private static String nam() {
        String debut = "CHAR%02d%02d%02d".formatted(ThreadLocalRandom.current().nextInt(50, 100),
                ThreadLocalRandom.current().nextInt(1, 13), ThreadLocalRandom.current().nextInt(1, 29));
        return IntStream.rangeClosed(0, 99).mapToObj(fin -> debut + "%02d".formatted(fin))
                .filter(candidat -> {
                    try {
                        new ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie(candidat);
                        return true;
                    } catch (RuntimeException invalide) {
                        return false;
                    }
                }).findFirst().orElseThrow();
    }

    /** L'équipe, et la visite d'hier, d'une heure, assignée à l'intervenante. */
    private record Prevu(UUID equipe, UUID occurrence, Instant debut) {
    }

    private Prevu prevoir(IdentifiantEtablissement ici, UUID louise) throws Exception {
        String code = ici.code();
        UUID equipe = UUID.randomUUID();
        jdbc.update("insert into equipe (identifiant, etablissement, code_point_de_service, libelle, active) "
                + "values (?, ?, 'CLSC', 'Soutien à domicile', true)", equipe, code);
        for (String membre : List.of(INTERVENANTE, PILOTE)) {
            jdbc.update("insert into equipe_membre (equipe_id, identifiant_utilisateur) values (?, ?)", equipe, membre);
        }
        Instant debut = Instant.now().minus(1, ChronoUnit.DAYS).truncatedTo(ChronoUnit.HOURS);
        UUID intervention = UUID.randomUUID();
        jdbc.update("insert into intervention_planifiee (identifiant, etablissement, equipe_id, usager_id, "
                + "service_valeur_id, mode_valeur_id, priorite_valeur_id, lieu, duree_minutes, fenetre_debut, "
                + "fenetre_fin, premier_jour, creee_par, creee_a) values "
                + "(?, ?, ?, ?, ?, ?, ?, '12, rue des Érables', 60, '08:00', '18:00', ?, ?, ?)", intervention, code,
                equipe, louise, valeur(ici, "service-offert", "SOINS_INFIRMIERS"),
                valeur(ici, "mode-d-intervention", "VISITE_A_DOMICILE"),
                valeur(ici, "priorite-d-intervention", "REGULIERE"), LocalDate.ofInstant(debut, FUSEAU), PILOTE,
                LocalDateTime.ofInstant(debut.minus(7, ChronoUnit.DAYS), ZoneOffset.UTC));
        UUID occurrence = UUID.randomUUID();
        jdbc.update("insert into occurrence_intervention (identifiant, intervention_id, etablissement, equipe_id, "
                + "usager_id, jour, debut, fin, deplacee) values (?, ?, ?, ?, ?, ?, ?, ?, false)", occurrence, intervention,
                code, equipe, louise, LocalDate.ofInstant(debut, FUSEAU), LocalDateTime.ofInstant(debut, ZoneOffset.UTC),
                LocalDateTime.ofInstant(debut.plus(1, ChronoUnit.HOURS), ZoneOffset.UTC));
        jdbc.update("insert into participant_occurrence (identifiant, occurrence_id, etablissement, usager_id, "
                + "intervenant, assigne_par, assigne_a) values (?, ?, ?, ?, ?, ?, ?)", UUID.randomUUID(), occurrence, code,
                louise, INTERVENANTE, PILOTE, LocalDateTime.ofInstant(debut.minus(1, ChronoUnit.DAYS), ZoneOffset.UTC));
        return new Prevu(equipe, occurrence, debut);
    }

    @Test
    @DisplayName("5.9 — la visite planifiée et confirmée fait la charge de l'intervenante, planifié contre réalisé")
    void chargeDeTravail() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID louise = usager(ici);
        Prevu prevu = prevoir(ici, louise);
        LocalDateTime debutLocal = LocalDateTime.ofInstant(prevu.debut(), FUSEAU);
        Map<String, Object> confirmation = new HashMap<>(Map.of("mode", "PAR_L_INTERVENANT",
                "statut", valeur(ici, "statut-de-realisation", "REALISE").toString(),
                "debut", debutLocal.toString(), "fin", debutLocal.plusMinutes(50).toString()));
        mvc.perform(comme(post("/api/services-rendus/occurrences/" + prevu.occurrence()), ici, INTERVENANTE,
                "ROLE_TS_INTERVENANT").content(JSON.writeValueAsString(confirmation))).andExpect(status().isCreated());
        LocalDate hier = LocalDate.ofInstant(prevu.debut(), FUSEAU);

        JsonNode charge = lire(pilote(get("/api/charges/travail?equipe=" + prevu.equipe() + "&du=" + hier.minusDays(1)
                + "&au=" + hier.plusDays(1)), ici));

        assertThat(charge.get("deLEquipe").get("minutesPlanifiees").asInt()).isEqualTo(60);
        assertThat(charge.get("deLEquipe").get("minutesRealisees").asInt()).isEqualTo(50);
        assertThat(charge.get("deLEquipe").get("directesPlanifiees").asInt())
                .as("la visite à domicile est semée « direct »").isEqualTo(60);
        assertThat(charge.get("deLEquipe").get("directesRealisees").asInt()).isEqualTo(50);
        JsonNode ligne = null;
        for (JsonNode candidate : charge.get("intervenants")) {
            if (candidate.get("intervenant").asString().equals(INTERVENANTE)) {
                ligne = candidate;
            }
        }
        assertThat(ligne).isNotNull();
        assertThat(ligne.get("heures").get("tauxDeRealisation").asInt()).isEqualTo(83);
        assertThat(charge.get("parMode").get(0).get("mode").get("libelle").asString()).isEqualTo("Visite à domicile");
        mvc.perform(pilote(get("/api/charges/travail?equipe=" + UUID.randomUUID()), ici))
                .andExpect(status().isNotFound());
        mvc.perform(comme(get("/api/charges/travail"), ici, INTERVENANTE, "ROLE_TS_INTERVENANT"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("5.10 — attribuer, compter, terminer; l'historique se garde; la base refuse de réécrire")
    void chargeDeCas() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID louise = usager(ici);
        prevoir(ici, louise);
        UUID pivot = valeur(ici, "role-aupres-de-l-usager", "INTERVENANT_PIVOT");
        Map<String, Object> commande = Map.of("usager", louise.toString(), "intervenant", INTERVENANTE,
                "role", pivot.toString());

        JsonNode historique = lire(pilote(post("/api/charges/cas/attributions"), ici)
                .content(JSON.writeValueAsString(commande)));
        String attribution = historique.get("attributions").get(0).get("identifiant").asString();
        assertThat(historique.get("attributions").get(0).get("exclusif").asBoolean()).isTrue();
        mvc.perform(pilote(post("/api/charges/cas/attributions"), ici).content(JSON.writeValueAsString(Map.of(
                "usager", louise.toString(), "intervenant", PILOTE, "role", pivot.toString()))))
                .andExpect(status().isUnprocessableEntity());

        JsonNode cas = lire(pilote(get("/api/charges/cas"), ici));
        assertThat(cas.get("intervenants").findValuesAsString("intervenant")).contains(INTERVENANTE);
        for (JsonNode ligne : cas.get("intervenants")) {
            if (ligne.get("intervenant").asString().equals(INTERVENANTE)) {
                assertThat(ligne.get("usagers").asInt()).isEqualTo(1);
                assertThat(ligne.get("provenance").asString()).isEqualTo("DEFAUT");
            }
        }

        JsonNode terminee = lire(pilote(post("/api/charges/cas/attributions/" + attribution + "/fin"), ici)
                .content(JSON.writeValueAsString(Map.of("motif", "Réorientation"))));
        assertThat(terminee.get("attributions").get(0).get("active").asBoolean()).isFalse();
        assertThat(terminee.get("attributions").get(0).get("motifDeFin").asString()).isEqualTo("Réorientation");
        assertThat(lire(pilote(get("/api/charges/cas/usagers/" + louise), ici)).get("attributions")).hasSize(1);

        assertThatThrownBy(() -> jdbc.update("update attribution_de_cas set intervenant = 'autre' where identifiant = ?",
                UUID.fromString(attribution))).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("delete from fin_attribution_de_cas where etablissement = ?", ici.code()))
                .hasMessageContaining("ajout seul");

        IdentifiantEtablissement ailleurs = nouvelEtablissement();
        mvc.perform(pilote(get("/api/charges/cas/usagers/" + louise), ailleurs)).andExpect(status().isNotFound());
        mvc.perform(pilote(post("/api/charges/cas/attributions/" + attribution + "/fin"), ailleurs)
                .content("{\"motif\":\"x\"}")).andExpect(status().isNotFound());
        mvc.perform(comme(get("/api/charges/cas"), ici, INTERVENANTE, "ROLE_TS_INTERVENANT"))
                .andExpect(status().isForbidden());
    }
}
