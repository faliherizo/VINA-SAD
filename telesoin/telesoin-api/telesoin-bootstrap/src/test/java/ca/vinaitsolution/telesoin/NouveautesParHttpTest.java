package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

/**
 * FONC-S12 — la version et les notes de livraison, par la voie HTTP.
 *
 * <p>Ce qui ne se voit qu'ici : que la version servie soit bien celle que Maven a écrite dans
 * build-info (et non une constante), et que l'adresse s'ouvre à toute session, quel que soit le
 * rôle, mais à aucune requête anonyme.
 */
@EssaiDIntegration
@AutoConfigureTestRestTemplate
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url="
                + "jdbc:h2:mem:telesoin-nouveautes;DB_CLOSE_DELAY=-1;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                + "DEFAULT_NULL_ORDERING=HIGH")
@ActiveProfiles("dev")
@DisplayName("Nouveautés par HTTP (FONC-S12)")
class NouveautesParHttpTest {

    @Autowired
    private TestRestTemplate client;

    private ResponseEntity<Map<String, Object>> consulter(String roles) {
        HttpHeaders entetes = new HttpHeaders();
        if (roles != null) {
            entetes.set("X-Telesoin-Utilisateur", "usager.demonstration");
            entetes.set("X-Telesoin-Etablissement", "SQ-CN");
            entetes.set("X-Telesoin-Roles", roles);
        }
        return client.exchange("/api/nouveautes", HttpMethod.GET, new HttpEntity<>(entetes),
                new ParameterizedTypeReference<>() { });
    }

    private static Properties construction() throws Exception {
        try (InputStream flux = NouveautesParHttpTest.class.getResourceAsStream("/META-INF/build-info.properties")) {
            Properties proprietes = new Properties();
            proprietes.load(flux);
            return proprietes;
        }
    }

    @Test
    @DisplayName("sert la version écrite par la construction, et les notes la plus récente d'abord")
    @SuppressWarnings("unchecked")
    void version() throws Exception {
        ResponseEntity<Map<String, Object>> reponse = consulter("ROLE_TS_USAGER");

        assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> version = (Map<String, Object>) reponse.getBody().get("version");
        assertThat(version.get("numero")).isEqualTo(construction().getProperty("build.version"));
        assertThat(version).containsKeys("commit", "construiteLe");
        List<Map<String, Object>> notes = (List<Map<String, Object>>) reponse.getBody().get("notes");
        assertThat(notes).isNotEmpty();
        assertThat(notes.getFirst()).containsKeys("date", "commit", "titre", "references");
        assertThat(notes).extracting(note -> (String) note.get("date"))
                .isSortedAccordingTo((a, b) -> b.compareTo(a));
    }

    @Test
    @DisplayName("s'ouvre à tout rôle, y compris l'exploitation")
    void toutRole() {
        assertThat(consulter("ROLE_TS_SUPER_ADMIN").getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(consulter("ROLE_TS_PARC").getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    @DisplayName("reste fermée à une requête anonyme")
    void anonyme() {
        assertThat(consulter(null).getStatusCode()).isIn(HttpStatus.UNAUTHORIZED, HttpStatus.FORBIDDEN);
    }
}
