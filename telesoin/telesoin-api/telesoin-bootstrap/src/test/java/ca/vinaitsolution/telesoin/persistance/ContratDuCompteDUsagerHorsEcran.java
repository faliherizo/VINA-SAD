package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * US-641 (ADR-0244) — contrat joué sur chaque SGBD, par la voie HTTP : l'écran des comptes refuse le rôle d'usager
 * (422, refus traduit), n'enregistre rien, et ouvre toujours le compte d'un proche aidant, dont le compte est
 * l'identité.
 */
public interface ContratDuCompteDUsagerHorsEcran {

    ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    String MOT_DE_PASSE = "MotDePasseAssezLong641!";

    MockMvc mvc();

    /** Un établissement de la base essayée, où l'administration ouvre ses comptes. */
    String etablissementDeLAdministration();

    private MockHttpServletRequestBuilder commeAdministration(MockHttpServletRequestBuilder requete) {
        return requete.header("X-Telesoin-Utilisateur", "admin.essai.641")
                .header("X-Telesoin-Etablissement", etablissementDeLAdministration())
                .header("X-Telesoin-Roles", "ROLE_TS_ADMINISTRATION")
                .contentType(MediaType.APPLICATION_JSON);
    }

    private MockHttpServletResponse ouvrir(String identifiant, List<String> roles, String langue) throws Exception {
        return mvc().perform(commeAdministration(post("/api/administration/comptes"))
                .header("Accept-Language", langue)
                .content(JSON.writeValueAsString(Map.of("identifiant", identifiant, "nomAffichage", "Essai US-641",
                        "roles", roles, "motDePasseInitial", MOT_DE_PASSE))))
                .andReturn().getResponse();
    }

    private List<String> comptesDeLEtablissement() throws Exception {
        MockHttpServletResponse reponse = mvc().perform(commeAdministration(get("/api/administration/comptes")))
                .andReturn().getResponse();
        assertThat(reponse.getStatus()).isEqualTo(200);
        JsonNode comptes = JSON.readTree(reponse.getContentAsString(StandardCharsets.UTF_8));
        return StreamSupport.stream(comptes.spliterator(), false).map(compte -> compte.get("identifiant").asString())
                .toList();
    }

    private static String nouveau(String prefixe) {
        return prefixe + "." + UUID.randomUUID().toString().substring(0, 8);
    }

    @Test
    @DisplayName("le rôle d'usager est refusé par 422, en français comme en anglais, et rien n'est enregistré")
    default void roleDUsagerRefuse() throws Exception {
        String seul = nouveau("usager.ecran");
        String melange = nouveau("usager.melange");

        MockHttpServletResponse francais = ouvrir(seul, List.of("ROLE_TS_USAGER"), "fr-CA");
        MockHttpServletResponse anglais = ouvrir(melange, List.of("ROLE_TS_PROCHE", "ROLE_TS_USAGER"), "en-CA");

        assertThat(francais.getStatus()).isEqualTo(422);
        assertThat(JSON.readTree(francais.getContentAsString(StandardCharsets.UTF_8)).get("detail").asString())
                .contains("invitation à usage unique");
        assertThat(anglais.getStatus()).isEqualTo(422);
        assertThat(JSON.readTree(anglais.getContentAsString(StandardCharsets.UTF_8)).get("detail").asString())
                .contains("single-use invitation");
        assertThat(comptesDeLEtablissement()).doesNotContain(seul, melange);
    }

    @Test
    @DisplayName("le compte d'un proche aidant s'ouvre toujours à l'écran des comptes")
    default void procheOuvert() throws Exception {
        String proche = nouveau("proche.ecran");

        MockHttpServletResponse reponse = ouvrir(proche, List.of("ROLE_TS_PROCHE"), "fr-CA");

        assertThat(reponse.getStatus()).as(reponse.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(201);
        assertThat(comptesDeLEtablissement()).contains(proche);
    }
}
