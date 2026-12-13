package ca.vinaitsolution.telesoin;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * La description OpenAPI cartographie toutes les adresses qui manipulent des renseignements de santé :
 * elle n'est servie qu'à une habilitation d'intégration, et à une seule adresse.
 *
 * <p>Le balayage ZAP du 2026-11-24 (ADR-0106) a trouvé l'écart : la configuration de springdoc était
 * rangée dans le document « prod » du fichier de configuration. Partout ailleurs, la description restait
 * servie sous l'adresse par défaut {@code /v3/api-docs}, que la règle d'habilitation ne vise pas — tout
 * compte authentifié la lisait.
 */
@EssaiDIntegration
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@DisplayName("Description OpenAPI réservée à l'intégration")
class DescriptionOpenApiReserveeTest {

    @Autowired
    private MockMvc mockMvc;

    private static MockHttpServletRequestBuilder en(String chemin, String role) {
        return get(chemin)
                .header("X-Telesoin-Utilisateur", "essai.openapi")
                .header("X-Telesoin-Etablissement", "SQ-CN")
                .header("X-Telesoin-Roles", role);
    }

    @Test
    @DisplayName("servie sous /api/openapi à une habilitation d'intégration")
    void servieALIntegration() throws Exception {
        mockMvc.perform(en("/api/openapi", "ROLE_TS_PILOTAGE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi").exists());
    }

    /**
     * Les corps homonymes de deux contrôleurs se confondaient en un seul schéma : la description attribuait à
     * l'activation du compte le corps d'un gabarit de plan, et l'analyse ZAP du 2026-12-12 envoyait ce corps-là.
     * Engendrer la description ici éprouve aussi la garde : deux types qui réclameraient le même nom la feraient
     * échouer, en les nommant.
     */
    @Test
    @DisplayName("chaque corps garde son propre schéma, nommé par son contrôleur")
    void corpsHomonymesDistincts() throws Exception {
        mockMvc.perform(en("/api/openapi", "ROLE_TS_PILOTAGE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/activation'].post.requestBody.content['application/json']"
                        + ".schema['$ref']").value("#/components/schemas/ActivationController.DemandeDActivation"))
                .andExpect(jsonPath("$.components.schemas['ActivationController.DemandeDActivation'].required")
                        .value(org.hamcrest.Matchers.containsInAnyOrder("jeton", "dateDeNaissance", "motDePasse")))
                .andExpect(jsonPath("$.components.schemas['ActivationController.DemandeDActivation'].properties.code")
                        .exists())
                .andExpect(jsonPath("$.components.schemas['GabaritsDePlanController.DemandeDActivation']"
                        + ".properties.version").exists());
    }

    @Test
    @DisplayName("refusée à un intervenant et à l'anonyme")
    void refuseeAuxAutres() throws Exception {
        mockMvc.perform(en("/api/openapi", "ROLE_TS_INTERVENANT")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/openapi")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("l'adresse par défaut de springdoc ne sert rien, quel que soit le profil")
    void adresseParDefautFermee() throws Exception {
        mockMvc.perform(en("/v3/api-docs", "ROLE_TS_INTERVENANT"))
                .andExpect(status().is4xxClientError());
        mockMvc.perform(en("/v3/api-docs", "ROLE_TS_PILOTAGE"))
                .andExpect(status().isNotFound());
    }
}
