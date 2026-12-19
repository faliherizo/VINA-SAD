package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import java.util.List;
import java.util.Map;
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
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

/**
 * US-627 — le paramétrage de base conforme, par la voie HTTP : les valeurs livrées se lisent à l'écran de
 * l'établissement, et l'établissement les change lui-même, sans livraison (critère 1.2).
 */
@EssaiDIntegration
@AutoConfigureTestRestTemplate
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url="
                + "jdbc:h2:mem:telesoin-parametrage-de-base;DB_CLOSE_DELAY=-1;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                + "DEFAULT_NULL_ORDERING=HIGH")
@ActiveProfiles("dev")
@DisplayName("Paramétrage de base conforme par HTTP (US-627)")
class ParametrageDeBaseHttpTest {

    private static final ParameterizedTypeReference<List<Map<String, Object>>> LISTE = new ParameterizedTypeReference<>() {
    };

    @Autowired
    private TestRestTemplate client;

    private static HttpHeaders entetes(String etablissement, String role) {
        HttpHeaders entetes = new HttpHeaders();
        entetes.set("X-Telesoin-Utilisateur", "admin.base");
        entetes.set("X-Telesoin-Etablissement", etablissement);
        entetes.set("X-Telesoin-Roles", role);
        entetes.setContentType(MediaType.APPLICATION_JSON);
        return entetes;
    }

    private Map<String, Object> module(String etablissement, String cle) {
        ResponseEntity<List<Map<String, Object>>> reponse = client.exchange("/api/administration/parametres",
                HttpMethod.GET, new HttpEntity<>(entetes(etablissement, "ROLE_TS_ADMINISTRATION")), LISTE);
        assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        return reponse.getBody().stream().filter(module -> cle.equals(module.get("module"))).findFirst().orElseThrow();
    }

    @SuppressWarnings("unchecked")
    private String enVigueur(String etablissement, String module, String cle) {
        return ((Map<String, String>) module(etablissement, module).get("enVigueur")).get(cle);
    }

    @Test
    @DisplayName("16.7 — le plafond d'un accès de soutien vaut 8 h, et l'établissement le règle lui-même")
    void plafondDuSoutien() {
        assertThat(enVigueur("SQ-CN", "plateforme", "soutienDureeMaximaleHeures")).isEqualTo("8");

        ResponseEntity<Map<String, Object>> fixe = client.exchange(
                "/api/administration/parametres/plateforme/soutienDureeMaximaleHeures", HttpMethod.PUT,
                new HttpEntity<>("{\"valeur\":\"4\"}", entetes("SQ-CN", "ROLE_TS_ADMINISTRATION")),
                new ParameterizedTypeReference<>() { });

        assertThat(fixe.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(fixe.getBody()).containsEntry("auteur", "admin.base");
        assertThat(enVigueur("SQ-CN", "plateforme", "soutienDureeMaximaleHeures")).isEqualTo("4");
    }

    @Test
    @DisplayName("18.8 — un établissement inscrit reçoit les paires de base, que son administration lève elle-même")
    void pairesDeBaseALInscription() {
        ResponseEntity<Map<String, Object>> inscrit = client.exchange("/api/exploitation/etablissements",
                HttpMethod.POST, new HttpEntity<>("{\"code\":\"SQ-BASE\",\"nom\":\"Établissement de base\"}",
                        entetes("SQ-CN", "ROLE_TS_SUPER_ADMIN")), new ParameterizedTypeReference<>() { });
        assertThat(inscrit.getStatusCode().is2xxSuccessful()).as(String.valueOf(inscrit.getBody())).isTrue();

        List<Map<String, Object>> paires = incompatibilites("SQ-BASE");
        assertThat(paires).extracting(paire -> paire.get("premiere") + " / " + paire.get("seconde"))
                .containsExactlyInAnyOrder("identite.roles.administrer / rapports.donnees.extraire",
                        "dossier-sante.dossier.consigner / identite.comptes.gerer");
        assertThat(paires).extracting(paire -> paire.get("declareePar")).containsOnly("plateforme");

        ResponseEntity<Void> levee = client.exchange("/api/administration/roles/incompatibilites/"
                        + paires.getFirst().get("id") + "/levee", HttpMethod.POST,
                new HttpEntity<>(entetes("SQ-BASE", "ROLE_TS_ADMINISTRATION")), Void.class);
        assertThat(levee.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(incompatibilites("SQ-BASE")).hasSize(1);
        assertThat(incompatibilites("SQ-CN")).as("un établissement déjà inscrit n'est pas touché").isEmpty();
    }

    private List<Map<String, Object>> incompatibilites(String etablissement) {
        ResponseEntity<List<Map<String, Object>>> reponse = client.exchange("/api/administration/roles/incompatibilites",
                HttpMethod.GET, new HttpEntity<>(entetes(etablissement, "ROLE_TS_ADMINISTRATION")), LISTE);
        assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        return reponse.getBody();
    }
}
