package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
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
 * US-594 (maquette M11; Devis 5.8; écart E-M1) — les prochaines visites de la personne suivie, de bout en bout sur la
 * vraie base : la personne les lit dans son espace, minimisées — ni adresse, ni équipe, ni identifiant de
 * l'intervenante; une autre personne suivie est refusée; chaque lecture est journalisée.
 */
@AutoConfigureMockMvc
@DisplayName("Prochaines visites de la personne suivie sur PostgreSQL (US-594, E-M1)")
class ProchainesVisitesSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final ZoneId FUSEAU = ZoneId.of("America/Toronto");
    private static final String PILOTE = "essai.prochaines.pilote";
    private static final String INTERVENANTE = "essai.prochaines.intervenante";

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;

    private static MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete,
                                                       IdentifiantEtablissement ici, String utilisateur, String role) {
        return requete.header("X-Telesoin-Utilisateur", utilisateur).header("X-Telesoin-Etablissement", ici.code())
                .header("X-Telesoin-Roles", role).contentType(MediaType.APPLICATION_JSON);
    }

    private JsonNode lire(MockHttpServletRequestBuilder requete) throws Exception {
        var reponse = mvc.perform(requete).andReturn().getResponse();
        String corps = reponse.getContentAsString(StandardCharsets.UTF_8);
        assertThat(reponse.getStatus()).as(corps).isBetween(200, 299);
        return JSON.readTree(corps);
    }

    private String valeur(IdentifiantEtablissement ici, String type, String code) throws Exception {
        for (JsonNode valeur : lire(comme(get("/api/referentiels/" + type), ici, PILOTE, "ROLE_TS_PILOTAGE"))) {
            if (valeur.get("code").asString().equals(code)) {
                return valeur.get("id").asString();
            }
        }
        throw new AssertionError("valeur absente des semences : " + type + "/" + code);
    }

    private String inscrire(IdentifiantEtablissement ici, String prenom) throws Exception {
        return lire(comme(post("/api/registre-usagers"), ici, "essai.inscription", "ROLE_TS_INSCRIPTION")
                .content(JSON.writeValueAsString(Map.of("nam", nam(), "nom", "Tremblay", "prenom", prenom,
                        "dateDeNaissance", "1948-03-12", "telephone", "418-555-0148")))).get("identifiant").asString();
    }

    @Test
    @DisplayName("la personne lit ses visites à venir, minimisées; une autre personne est refusée; tout est journalisé")
    void prochainesVisites() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID equipe = UUID.randomUUID();
        jdbc.update("insert into equipe (identifiant, etablissement, code_point_de_service, libelle, active) "
                + "values (?, ?, 'CLSC', 'Soutien à domicile', true)", equipe, ici.code());
        jdbc.update("insert into equipe_membre (equipe_id, identifiant_utilisateur) values (?, ?)", equipe, PILOTE);
        String louise = inscrire(ici, "Louise");
        String paul = inscrire(ici, "Paul");
        LocalDate jour = LocalDate.now(FUSEAU).plusDays(3);
        lire(comme(post("/api/planification/interventions"), ici, PILOTE, "ROLE_TS_PILOTAGE")
                .content(JSON.writeValueAsString(Map.of("equipe", equipe.toString(), "usager", louise,
                        "service", valeur(ici, "service-offert", "SOINS_INFIRMIERS"),
                        "mode", valeur(ici, "mode-d-intervention", "VISITE_A_DOMICILE"),
                        "priorite", valeur(ici, "priorite-d-intervention", "REGULIERE"),
                        "lieu", "12, rue des Érables", "dureeMinutes", 45, "fenetreDebut", "09:10",
                        "fenetreFin", "11:00", "premierJour", jour.toString()))));

        JsonNode visites = lire(comme(get("/api/espace-usager/" + louise + "/prochaines-visites"), ici, louise,
                "ROLE_TS_USAGER"));

        assertThat(visites).hasSize(1);
        JsonNode visite = visites.get(0);
        assertThat(visite.get("jour").asString()).isEqualTo(jour.toString());
        assertThat(visite.get("vers").asString()).isEqualTo("09:00");
        assertThat(visite.get("service").asString()).isEqualTo("Soins infirmiers");
        assertThat(visite.get("annulee").asBoolean()).isFalse();
        assertThat(visite.has("profession")).as("personne n'est encore assigné : le champ est omis").isFalse();
        List<String> champs = new java.util.ArrayList<>();
        visite.propertyNames().forEach(champs::add);
        assertThat(champs).containsExactlyInAnyOrder("identifiant", "jour", "vers", "dureeMinutes", "service", "mode",
                "deplacee", "annulee");
        assertThat(visite.toString()).doesNotContain("Érables", INTERVENANTE, equipe.toString());

        mvc.perform(comme(get("/api/espace-usager/" + louise + "/prochaines-visites"), ici, paul, "ROLE_TS_USAGER"))
                .andExpect(status().isForbidden());
        assertThat(lire(comme(get("/api/espace-usager/" + paul + "/prochaines-visites"), ici, paul,
                "ROLE_TS_USAGER"))).isEmpty();
        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where etablissement = ? "
                + "and acte = 'CONSULTER_L_ESPACE_USAGER'", Long.class, ici.code()))
                .as("chaque lecture est journalisée, refus compris").isGreaterThanOrEqualTo(3);
    }

    /** Un NAM valide et propre à l'essai : la base refuse deux usagers au même NAM. */
    private static String nam() {
        String debut = "PROV%02d%02d%02d".formatted(ThreadLocalRandom.current().nextInt(50, 100),
                ThreadLocalRandom.current().nextInt(1, 13), ThreadLocalRandom.current().nextInt(1, 29));
        return IntStream.rangeClosed(0, 99).mapToObj(fin -> debut + "%02d".formatted(fin))
                .filter(NumeroAssuranceMaladie::estValide).findFirst().orElseThrow();
    }
}
