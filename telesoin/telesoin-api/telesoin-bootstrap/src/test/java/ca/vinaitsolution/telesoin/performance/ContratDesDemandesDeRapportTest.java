package ca.vinaitsolution.telesoin.performance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Une demande de rapport n'est plus liée implicitement par Spring MVC (CVE-2026-59282; registre C-2026-007) : le
 * contrat servi décrit toujours ses sept paramètres, une valeur mal écrite reste refusée en 400, et un chemin de
 * propriété glissé dans l'adresse n'atteint plus rien.
 */
@EssaiDIntegration
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@DisplayName("Contrat d'une demande de rapport lue sans liaison implicite")
class ContratDesDemandesDeRapportTest {

    private static final List<String> PARAMETRES = List.of("debut", "fin", "jours", "territoire", "filtre", "tri",
            "sens");
    private static final String RAPPORT = "/api/rapports/delais_des_demandes";

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("le contrat servi décrit les sept paramètres d'adresse des trois opérations")
    void contratDecritLesParametres() throws Exception {
        String corps = mockMvc.perform(pilote(get("/api/openapi"))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode chemins = JsonMapper.builderWithJackson2Defaults().build().readTree(corps).path("paths");

        for (String chemin : List.of("/api/rapports/{code}", "/api/rapports/{code}/csv",
                "/api/rapports/{code}/detail")) {
            List<String> enAdresse = new ArrayList<>();
            chemins.path(chemin).path("get").path("parameters").forEach(parametre -> {
                if ("query".equals(parametre.path("in").asString())) {
                    enAdresse.add(parametre.path("name").asString());
                }
            });
            assertThat(enAdresse).as(chemin).containsAll(PARAMETRES).doesNotContain("demande");
        }
    }

    @Test
    @DisplayName("un nombre de jours mal écrit est refusé en 400; un chemin de propriété est ignoré")
    void valeursMalEcritesEtCheminsDePropriete() throws Exception {
        mockMvc.perform(pilote(get(RAPPORT).param("jours", "sept"))).andExpect(status().isBadRequest());
        mockMvc.perform(pilote(get(RAPPORT).param("jours", "7").param("class.module.classLoader.x", "y")
                .param("filtre[0].valeur", "z"))).andExpect(status().isOk());
    }

    private static MockHttpServletRequestBuilder pilote(MockHttpServletRequestBuilder requete) {
        return requete.header("X-Telesoin-Utilisateur", "essai.rapport")
                .header("X-Telesoin-Etablissement", "SQ-CN")
                .header("X-Telesoin-Roles", "ROLE_TS_PILOTAGE");
    }
}
