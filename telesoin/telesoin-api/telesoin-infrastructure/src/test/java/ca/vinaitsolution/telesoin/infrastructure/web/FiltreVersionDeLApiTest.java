package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

/**
 * Versionnement de l'API par en-tête (Devis 19.2, ADR-0049) : les adresses ne changent pas, la
 * version se lit et se demande dans {@code Api-Version}.
 */
@DisplayName("Version de l'API")
class FiltreVersionDeLApiTest {

    private final FiltreVersionDeLApi filtre = new FiltreVersionDeLApi();

    private MockHttpServletResponse passer(String adresse, String version) throws Exception {
        MockHttpServletRequest requete = new MockHttpServletRequest("GET", adresse);
        if (version != null) {
            requete.addHeader(FiltreVersionDeLApi.ENTETE, version);
        }
        MockHttpServletResponse reponse = new MockHttpServletResponse();
        MockFilterChain chaine = new MockFilterChain();
        filtre.doFilter(requete, reponse, chaine);
        if (reponse.getStatus() == 200) {
            assertThat(chaine.getRequest()).as("la requête servie poursuit sa route").isNotNull();
        }
        return reponse;
    }

    @Test
    @DisplayName("sans demande, la version en vigueur est servie et annoncée")
    void parDefaut() throws Exception {
        MockHttpServletResponse reponse = passer("/api/navigation", null);

        assertThat(reponse.getStatus()).isEqualTo(200);
        assertThat(reponse.getHeader("Api-Version")).isEqualTo("1");
    }

    @Test
    @DisplayName("la version en vigueur, demandée, est servie")
    void versionServie() throws Exception {
        assertThat(passer("/api/navigation", " 1 ").getStatus()).isEqualTo(200);
    }

    @Test
    @DisplayName("une version que la plateforme ne sert pas est refusée, jamais servie par une autre")
    void versionInconnue() throws Exception {
        MockHttpServletResponse reponse = passer("/api/navigation", "2");

        assertThat(reponse.getStatus()).isEqualTo(400);
        assertThat(reponse.getHeader("Api-Version")).isEqualTo("1");
        JsonNode probleme = JsonMapper.builderWithJackson2Defaults().build().readTree(reponse.getContentAsString());
        assertThat(probleme.get("title").asString()).isEqualTo("Version d'API non servie");
        assertThat(probleme.get("detail").asString()).contains("version 1");
    }

    @Test
    @DisplayName("hors de l'API, l'en-tête n'est ni lu ni écrit")
    void horsDeLApi() throws Exception {
        MockHttpServletResponse reponse = passer("/actuator/health", "2");

        assertThat(reponse.getStatus()).isEqualTo(200);
        assertThat(reponse.getHeader("Api-Version")).isNull();
    }
}
