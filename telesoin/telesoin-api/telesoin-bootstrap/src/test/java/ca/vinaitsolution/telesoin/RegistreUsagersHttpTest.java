package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

/**
 * Registre des usagers, par la voie HTTP.
 *
 * <p>Trois voies d'entrée, une seule fiche. Ce que seul un essai par HTTP établit : l'envoi
 * multipart du fichier, le décodage de son encodage, et le fait que le rapatriement du dossier
 * clinique de démonstration produise une fiche exploitable — c'est-à-dire que les numéros
 * d'assurance maladie du jeu de démonstration passent la validation du domaine. Un jeu qui ne la
 * passerait pas ferait échouer la démonstration elle-même, et ferait douter de la validation plutôt
 * que du jeu.
 */
@EssaiDIntegration
@AutoConfigureTestRestTemplate
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url="
                + "jdbc:h2:mem:telesoin-registre;DB_CLOSE_DELAY=-1;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                + "DEFAULT_NULL_ORDERING=HIGH")
@ActiveProfiles("dev")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("Registre des usagers par HTTP")
class RegistreUsagersHttpTest {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String NAM_LOUISE = "TREL48031212";
    private static final String NAM_ROBERT = "GAGR52110518";

    @Autowired
    private TestRestTemplate client;

    private HttpHeaders inscription() {
        HttpHeaders entetes = new HttpHeaders();
        entetes.set("X-Telesoin-Utilisateur", "agent.inscription");
        entetes.set("X-Telesoin-Etablissement", "SQ-CN");
        entetes.set("X-Telesoin-Roles", "ROLE_TS_INSCRIPTION");
        entetes.setContentType(MediaType.APPLICATION_JSON);
        return entetes;
    }

    private ResponseEntity<String> get(String chemin) {
        return client.exchange(chemin, HttpMethod.GET, new HttpEntity<>(inscription()), String.class);
    }

    private ResponseEntity<String> post(String chemin, String corps) {
        return client.exchange(chemin, HttpMethod.POST, new HttpEntity<>(corps, inscription()),
                String.class);
    }

    @Test
    @Order(1)
    @DisplayName("le dossier clinique de démonstration rend des identités exploitables")
    void annuaireDeDemonstration() throws Exception {
        ResponseEntity<String> reponse = get("/api/registre-usagers/dossier-clinique?terme=");

        assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode corps = JSON.readTree(reponse.getBody());

        // Le libellé dit lequel des deux répond : rapatrier une identité fictive dans un dossier de
        // suivi réel serait une erreur difficile à défaire.
        assertThat(corps.path("source").asString()).contains("démonstration");
        assertThat(corps.path("identites")).isNotEmpty();
        assertThat(corps.path("identites").get(0).path("namFormate").asString()).contains("-");
    }

    @Test
    @Order(2)
    @DisplayName("crée une fiche à la main")
    void creation() throws Exception {
        ResponseEntity<String> reponse = post("/api/registre-usagers", """
                {"nam":"%s","nom":"Tremblay","prenom":"Louise","dateDeNaissance":"1948-03-12",
                 "telephone":"418-555-0000"}""".formatted(NAM_LOUISE));

        assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(JSON.readTree(reponse.getBody()).path("nomAffichage").asString())
                .isEqualTo("Tremblay, Louise");
    }

    @Test
    @Order(3)
    @DisplayName("montre les écarts avec le dossier clinique avant de rapatrier")
    void comparaison() throws Exception {
        ResponseEntity<String> reponse =
                get("/api/registre-usagers/dossier-clinique/" + NAM_LOUISE + "/comparaison");

        assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode corps = JSON.readTree(reponse.getBody());

        assertThat(corps.path("issue").asString()).isEqualTo("DIVERGENT");
        assertThat(corps.path("ecarts")).anySatisfy(ecart ->
                assertThat(ecart.path("champ").asString()).isEqualTo("telephone"));
    }

    @Test
    @Order(4)
    @DisplayName("refuse d'écraser une fiche divergente sans confirmation")
    void rapatriementRefuse() {
        ResponseEntity<String> reponse = post("/api/registre-usagers/dossier-clinique/rapatriement",
                """
                {"nam":"%s","ecraserLesEcarts":false}""".formatted(NAM_LOUISE));

        assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
    }

    @Test
    @Order(5)
    @DisplayName("rapatrie après confirmation, sans créer de seconde fiche")
    void rapatriementConfirme() throws Exception {
        ResponseEntity<String> reponse = post("/api/registre-usagers/dossier-clinique/rapatriement",
                """
                {"nam":"%s","ecraserLesEcarts":true}""".formatted(NAM_LOUISE));

        assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(JSON.readTree(reponse.getBody()).path("telephone").asString())
                .isEqualTo("418-555-0148");

        JsonNode recherche = JSON.readTree(get("/api/registre-usagers?terme=Tremblay").getBody());
        assertThat(recherche.path("total").asInt()).isEqualTo(1);
    }

    @Test
    @Order(6)
    @DisplayName("importe un fichier et rend un compte rendu ligne par ligne")
    void importDeFichier() throws Exception {
        String fichier = """
                nam;nom;prenom;dateDeNaissance;telephone
                %s;Tremblay;Louise;1948-03-12;418-555-0148
                %s;Gagnon;Robert;1952-11-05;418-555-0152
                PAS-UN-NAM;Boucher;Sophie;1973-06-20;
                """.formatted(NAM_LOUISE, NAM_ROBERT);

        JsonNode compte = JSON.readTree(envoyerLeFichier(fichier.getBytes(StandardCharsets.UTF_8)));

        assertThat(compte.path("creees").asInt()).isEqualTo(1);
        assertThat(compte.path("deja").asInt()).isEqualTo(1);
        assertThat(compte.path("refusees").asInt()).isEqualTo(1);
        assertThat(compte.path("refus").get(0).path("numeroLigne").asInt()).isEqualTo(4);
    }

    @Test
    @Order(7)
    @DisplayName("lit un fichier encodé en Latin-1 sans abîmer les accents")
    void encodageHerite() throws Exception {
        // « Côté » en Latin-1 : un export de tableur Windows arrive encore couramment ainsi, et le
        // refuser obligerait l'utilisateur à convertir son fichier — ce qu'il fera mal.
        // Un numéro qui n'appartient à personne du jeu de démonstration : celui-ci en fait
        // désormais partie, et l'import n'aurait plus rien à créer — l'essai passerait à côté de ce
        // qu'il éprouve, l'encodage.
        String fichier = "nam;nom;prenom;dateDeNaissance\nCOTS73062002;Côté;Sophie;1973-06-20\n";

        JsonNode compte = JSON.readTree(
                envoyerLeFichier(fichier.getBytes(StandardCharsets.ISO_8859_1)));

        assertThat(compte.path("creees").asInt()).isEqualTo(1);
        assertThat(compte.path("usagers").get(0).path("nom").asString()).isEqualTo("Côté");
    }

    @Test
    @Order(8)
    @DisplayName("documente le format attendu du fichier")
    void formatDocumente() throws Exception {
        JsonNode format = JSON.readTree(get("/api/registre-usagers/import/format").getBody());

        assertThat(format.path("attendues")).isNotEmpty();
        assertThat(format.path("exemple").asString()).contains("nam");
    }

    @Test
    @Order(9)
    @DisplayName("l'écriture reste réservée à l'inscription")
    void habilitationExigee() {
        HttpHeaders intervenante = new HttpHeaders();
        intervenante.set("X-Telesoin-Utilisateur", "inf.tremblay");
        intervenante.set("X-Telesoin-Etablissement", "SQ-CN");
        intervenante.set("X-Telesoin-Roles", "ROLE_TS_INTERVENANT");
        intervenante.setContentType(MediaType.APPLICATION_JSON);

        ResponseEntity<String> reponse = client.exchange("/api/registre-usagers", HttpMethod.POST,
                new HttpEntity<>("""
                        {"nam":"%s","nom":"X","prenom":"Y","dateDeNaissance":"1950-01-01"}"""
                        .formatted(NAM_ROBERT), intervenante), String.class);

        assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    private String envoyerLeFichier(byte[] contenu) {
        HttpHeaders entetes = inscription();
        entetes.setContentType(MediaType.MULTIPART_FORM_DATA);

        MultiValueMap<String, Object> corps = new LinkedMultiValueMap<>();
        corps.add("fichier", new ByteArrayResource(contenu) {
            @Override
            public String getFilename() {
                return "usagers.csv";
            }
        });

        return client.exchange("/api/registre-usagers/import", HttpMethod.POST,
                new HttpEntity<>(corps, entetes), String.class).getBody();
    }
}
