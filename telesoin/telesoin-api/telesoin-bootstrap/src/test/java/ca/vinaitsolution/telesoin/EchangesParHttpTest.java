package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

/**
 * L'annuaire des échanges entre intervenants, par la voie HTTP et sur les comptes de la démonstration (ADR-0182).
 *
 * <p>Ce que seul cet essai établit : la permission d'échanger se résout, pour chaque compte de l'annuaire, par les
 * modèles de rôle réellement semés. La campagne OVH avait trouvé l'usager, son proche et l'exploitation parmi les
 * « collègues » proposés à une infirmière; un fil à deux avec l'usager s'ouvrait.
 */
@EssaiDIntegration
@AutoConfigureTestRestTemplate
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url="
                + "jdbc:h2:mem:telesoin-echanges;DB_CLOSE_DELAY=-1;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                + "DEFAULT_NULL_ORDERING=HIGH")
@ActiveProfiles("dev")
@DisplayName("Annuaire des échanges par HTTP")
class EchangesParHttpTest {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();

    @Autowired
    private TestRestTemplate client;

    private static HttpHeaders infirmiere() {
        HttpHeaders entetes = new HttpHeaders();
        entetes.set("X-Telesoin-Utilisateur", "inf.tremblay");
        entetes.set("X-Telesoin-Etablissement", "SQ-CN");
        entetes.set("X-Telesoin-Roles", "ROLE_TS_INTERVENANT");
        entetes.setContentType(MediaType.APPLICATION_JSON);
        return entetes;
    }

    @Test
    @DisplayName("l'annuaire ne propose que des personnes qui échangent : ni usager, ni proche, ni compte technique")
    void annuaire() throws Exception {
        ResponseEntity<String> reponse = client.exchange("/api/echanges/annuaire", HttpMethod.GET,
                new HttpEntity<>(infirmiere()), String.class);

        assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<String> collegues = new ArrayList<>();
        for (JsonNode personne : JSON.readTree(reponse.getBody()).path("collegues")) {
            collegues.add(personne.path("compte").asString());
        }
        assertThat(collegues).contains("dr.gagnon", "agent.inscription")
                .doesNotContain("inf.tremblay", "louise.tremblay", "proche.demonstration", "exploitation",
                        "admin.capitale", "magasin.capitale", "rpa.demonstration");
    }

    @Test
    @DisplayName("un fil à deux avec l'usager est introuvable, comme avec tout compte qui n'échange pas")
    void filADeuxAvecLUsager() {
        ResponseEntity<String> reponse = client.exchange("/api/echanges/a-deux", HttpMethod.POST,
                new HttpEntity<>("{\"compte\":\"louise.tremblay\"}", infirmiere()), String.class);

        assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
