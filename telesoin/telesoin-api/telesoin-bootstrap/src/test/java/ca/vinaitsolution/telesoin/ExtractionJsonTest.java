package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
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
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

/**
 * Extraction en JSON — section 16 de l'avis.
 *
 * <p>L'avis demande des formats « courants et exploitables, notamment CSV, XLSX, JSON ». Le CSV se
 * charge dans un tableur ; le JSON se consomme par programme sans qu'un analyste ait à deviner un
 * séparateur, un encodage ou une convention de guillemets.
 *
 * <p>Ce qui se joue ici est l'<strong>échappement</strong>. Un motif d'alerte contient des
 * guillemets français, des virgules, parfois un saut de ligne : un échappement approximatif produit
 * un fichier que l'analyste ne découvre inexploitable qu'au moment de l'ouvrir — souvent des
 * semaines après l'extraction, quand la période n'est plus reproductible à l'identique.
 */
@EssaiDIntegration
@AutoConfigureTestRestTemplate
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url="
                + "jdbc:h2:mem:telesoin-extraction-json;DB_CLOSE_DELAY=-1;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                + "DEFAULT_NULL_ORDERING=HIGH")
@ActiveProfiles("dev")
@DisplayName("Extraction JSON")
class ExtractionJsonTest {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();

    @Autowired
    private TestRestTemplate client;

    private HttpHeaders analyste() {
        HttpHeaders entetes = new HttpHeaders();
        entetes.set("X-Telesoin-Utilisateur", "analyste");
        entetes.set("X-Telesoin-Etablissement", "SQ-CN");
        entetes.set("X-Telesoin-Roles", "ROLE_TS_EXTRACTION");
        return entetes;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> lire(String corps) throws Exception {
        return JSON.readValue(corps, List.class);
    }

    private ResponseEntity<String> extraire(String jeu, String extension) {
        Instant fin = Instant.now();
        Instant debut = fin.minus(Duration.ofDays(365));
        return client.exchange(
                "/api/extraction/%s.%s?debut=%s&fin=%s".formatted(jeu, extension, debut, fin),
                HttpMethod.GET, new HttpEntity<>(analyste()), String.class);
    }

    @Test
    @DisplayName("rend un tableau d'objets nommés, non de valeurs positionnelles")
    void objetsNommes() throws Exception {
        ResponseEntity<String> reponse = extraire("mesures", "json");

        assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.OK);

        List<Map<String, Object>> lignes = lire(reponse.getBody());
        assertThat(lignes).isNotEmpty();

        // Un tableau de valeurs obligerait à relire l'ordre des colonnes ailleurs, et une colonne
        // insérée un jour décalerait silencieusement toutes les lectures déjà écrites.
        assertThat(lignes.getFirst()).containsKeys("usager", "parametre", "valeur");
    }

    @Test
    @DisplayName("chaque jeu du catalogue s'extrait et se relit")
    void tousLesJeux() throws Exception {
        for (String jeu : List.of("mesures", "mesures_attendues", "alertes", "suivis")) {
            ResponseEntity<String> reponse = extraire(jeu, "json");

            assertThat(reponse.getStatusCode())
                    .as("le jeu « %s » doit s'extraire", jeu)
                    .isEqualTo(HttpStatus.OK);
            assertThat(lire(reponse.getBody()))
                    .as("le jeu « %s » doit se relire sans exception d'analyse", jeu)
                    .isNotNull();
        }
    }

    @Test
    @DisplayName("les deux formats rendent le même nombre de lignes")
    void memeContenuQueLeCsv() throws Exception {
        List<Map<String, Object>> enJson = lire(extraire("mesures", "json").getBody());
        String csv = String.valueOf(extraire("mesures", "csv").getBody());

        long lignesCsv = csv.lines().filter(ligne -> !ligne.isBlank()).count() - 1; // moins l'en-tête

        // Deux formats du même jeu qui ne rendraient pas la même chose feraient douter des deux.
        assertThat(enJson).hasSize((int) lignesCsv);
    }

    @Test
    @DisplayName("un jeu inconnu est refusé, non rendu vide")
    void jeuInconnu() {
        // Rendre « [] » pour un nom mal orthographié ferait conclure à l'absence de données, et
        // l'analyste chercherait longtemps du côté de la période.
        assertThat(extraire("jeu-qui-n-existe-pas", "json").getStatusCode())
                .isNotEqualTo(HttpStatus.OK);
    }

    @Test
    @DisplayName("le serveur d'essai n'écoute que sur la boucle locale")
    void serveurDEssaiSurLaBoucleLocale(
            @Autowired org.springframework.boot.web.server.servlet.context.ServletWebServerApplicationContext contexte) {
        /*
         * Garde de src/test/resources/config/application.properties. Écoutant sur toutes les
         * adresses, le serveur pouvait se faire doubler sur 127.0.0.1 par un autre programme lié au
         * même port : cette classe a ainsi reçu, d'un tiers, quatre 404 en HTML dans une
         * construction complète. Retirer le réglage ferait revenir l'échec, rarement et ailleurs.
         */
        var tomcat = (org.springframework.boot.tomcat.TomcatWebServer) contexte.getWebServer();
        Object adresse = tomcat.getTomcat().getConnector().getProperty("address");

        assertThat(adresse).isInstanceOf(java.net.InetAddress.class);
        assertThat(((java.net.InetAddress) adresse).isLoopbackAddress()).isTrue();
    }

    @Test
    @DisplayName("l'extraction reste réservée à qui en a le droit")
    void habilitationExigee() {
        HttpHeaders usager = new HttpHeaders();
        usager.set("X-Telesoin-Utilisateur", "11111111-1111-4111-8111-111111111111");
        usager.set("X-Telesoin-Etablissement", "SQ-CN");
        usager.set("X-Telesoin-Roles", "ROLE_TS_USAGER");

        Instant fin = Instant.now();
        ResponseEntity<String> reponse = client.exchange(
                "/api/extraction/mesures.json?debut=%s&fin=%s".formatted(fin.minus(Duration.ofDays(1)), fin),
                HttpMethod.GET, new HttpEntity<>(usager), String.class);

        assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }
}
