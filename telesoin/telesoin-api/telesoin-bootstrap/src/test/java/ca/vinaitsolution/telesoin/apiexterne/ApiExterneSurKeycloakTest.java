package ca.vinaitsolution.telesoin.apiexterne;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.persistance.SurPostgresReel;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.MountableFile;

/**
 * L'API d'échange externe contre un <strong>Keycloak réel</strong> et un <strong>PostgreSQL réel</strong>
 * (critères 8.4 et 19.2 du Devis, ADR-0096) : de vrais jetons {@code client_credentials} émis par le royaume du bac à
 * sable ({@code bac-a-sable/keycloak}), vérifiés par la plateforme contre les clés publiées, puis admis ou refusés selon
 * l'enregistrement du client par l'établissement.
 *
 * <p>L'émetteur de l'organisme (QR-29) se substitue au bac à sable par la seule configuration
 * {@code telesoin.api-externe.emetteur}. La liaison au certificat (RFC 8705) exige un émetteur derrière TLS mutuel :
 * elle est éprouvée par l'émetteur d'essai des essais unitaires et des scénarios BDD.
 */
@AutoConfigureMockMvc
@DisplayName("API d'échange externe contre Keycloak et PostgreSQL réels (critères 8.4 et 19.2, ADR-0096)")
class ApiExterneSurKeycloakTest extends SurPostgresReel {

    private static final String ROYAUME = "telesoin-bac-a-sable";
    private static final String ALPHA = "partenaire-alpha";
    private static final String SECRET_ALPHA = "bac-a-sable-secret-alpha-non-confidentiel";
    private static final String GAMMA = "partenaire-gamma";
    private static final String SECRET_GAMMA = "bac-a-sable-secret-gamma-non-confidentiel";
    private static final String RELEVE = "releve-des-horaires";
    private static final String SECRET_RELEVE = "bac-a-sable-secret-releve-non-confidentiel";
    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static GenericContainer<?> keycloak;

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;

    /* Un établissement préparé une fois pour la classe : un identifiant de client ne s'enregistre qu'une fois. */
    private static PortailDEssai portail;
    private static PortailDEssai.Situation situation;
    private static String gamma;

    @SuppressWarnings("resource") // conteneur de la JVM, arrêté par Testcontainers (Ryuk) à la sortie
    private static synchronized GenericContainer<?> keycloak() {
        if (keycloak == null) {
            Path royaume = Path.of("..", "..", "bac-a-sable", "keycloak", "telesoin-bac-a-sable-realm.json")
                    .toAbsolutePath().normalize();
            keycloak = new GenericContainer<>("quay.io/keycloak/keycloak:26.3")
                    .withCopyFileToContainer(MountableFile.forHostPath(royaume), "/opt/keycloak/data/import/royaume.json")
                    .withCommand("start-dev", "--import-realm")
                    .withExposedPorts(8080)
                    // Une machine chargée met plusieurs minutes à préparer Keycloak au premier démarrage.
                    .waitingFor(Wait.forHttp("/realms/" + ROYAUME + "/.well-known/openid-configuration")
                            .forPort(8080).withStartupTimeout(Duration.ofMinutes(8)));
            keycloak.start();
        }
        return keycloak;
    }

    private static String emetteur() {
        return "http://" + keycloak().getHost() + ":" + keycloak().getMappedPort(8080) + "/realms/" + ROYAUME;
    }

    @DynamicPropertySource
    static void emetteurDuBacASable(DynamicPropertyRegistry registre) {
        registre.add("telesoin.api-externe.emetteur", ApiExterneSurKeycloakTest::emetteur);
        registre.add("telesoin.api-externe.audience", () -> "telesoin-api-externe");
    }

    @BeforeEach
    void preparer() throws Exception {
        if (situation != null) {
            return;
        }
        IdentifiantEtablissement ici = nouvelEtablissement();
        portail = new PortailDEssai(mvc, jdbc, ici);
        situation = portail.preparer();
        enregistrer(ALPHA, List.of("telesoin.demandes.lire", "telesoin.demandes.repondre", "telesoin.mandats.echanger"));
        gamma = enregistrer(GAMMA, List.of("telesoin.demandes.lire"));
        enregistrer(RELEVE, List.of("telesoin.horaires.relever"));
    }

    @Test
    @DisplayName("refus par défaut : sans jeton, client non enregistré, autre audience, en-têtes de développement → 401")
    void refusParDefaut() throws Exception {
        MockHttpServletResponse sansJeton = mvc.perform(get("/api/externe/v1/portail")).andReturn().getResponse();
        assertThat(sansJeton.getStatus()).isEqualTo(401);
        assertThat(sansJeton.getHeader("WWW-Authenticate")).startsWith("Bearer");
        assertThat(sansJeton.getContentType()).startsWith("application/problem+json");

        assertThat(statut(get("/api/externe/v1/portail"), jeton("partenaire-beta",
                "bac-a-sable-secret-beta-non-confidentiel", "telesoin.demandes.lire"))).isEqualTo(401);
        assertThat(statut(get("/api/externe/v1/portail"), jeton("autre-api", "bac-a-sable-secret-autre-non-confidentiel",
                "telesoin.demandes.lire"))).as("jeton sans l'audience de la plateforme").isEqualTo(401);
        assertThat(mvc.perform(portail.comme(get("/api/externe/v1/portail"), situation.compteDeService(),
                "ROLE_TS_PARTENAIRE")).andReturn().getResponse().getStatus())
                .as("les en-têtes d'identité de développement n'authentifient jamais l'API externe").isEqualTo(401);
        assertThat(statut(get("/api/externe/v1/portail"), "pas.un.jeton")).isEqualTo(401);
    }

    @Test
    @DisplayName("le client enregistré lit, répond et écrit selon ses scopes; l'établissement vient de l'enregistrement")
    void parcoursDuPartenaire() throws Exception {
        String lire = jeton(ALPHA, SECRET_ALPHA, "telesoin.demandes.lire");

        MockHttpServletResponse lu = executer(get("/api/externe/v1/portail"), lire);
        assertThat(lu.getStatus()).as(lu.getContentAsString()).isEqualTo(200);
        assertThat(lu.getContentAsString(StandardCharsets.UTF_8)).contains(situation.orientation())
                .contains("EÉSAD de la Côte");
        assertThat(lu.getHeader("RateLimit-Limit")).as("même quota que le reste de l'API").isNotNull();
        assertThat(lu.getHeader("Set-Cookie")).as("aucune session, aucun témoin").isNull();

        MockHttpServletResponse sansScope = executer(post("/api/externe/v1/orientations/{o}/reponse",
                situation.orientation()).content("{\"statut\":\"ACCEPTEE\"}"), lire);
        assertThat(sansScope.getStatus()).as("scope repondre absent du jeton").isEqualTo(403);

        String repondre = jeton(ALPHA, SECRET_ALPHA, "telesoin.demandes.lire telesoin.demandes.repondre "
                + "telesoin.mandats.echanger");
        MockHttpServletResponse accepte = executer(post("/api/externe/v1/orientations/{o}/reponse",
                situation.orientation()).content("{\"statut\":\"ACCEPTEE\"}"), repondre);
        assertThat(accepte.getStatus()).as(accepte.getContentAsString()).isEqualTo(200);
        String mandat = JSON.readTree(accepte.getContentAsString(StandardCharsets.UTF_8)).get("mandats").get(0)
                .get("identifiant").asString();
        assertThat(executer(post("/api/externe/v1/mandats/{m}/messages", mandat)
                .content("{\"texte\":\"Première visite planifiée.\"}"), repondre).getStatus()).isEqualTo(200);
        assertThat(jdbc.queryForObject("select accepte_par from mandat_partenaire where identifiant = ?::uuid",
                String.class, mandat)).as("acte imputé au compte de service").isEqualTo(situation.compteDeService());

        String deposer = jeton(ALPHA, SECRET_ALPHA, "telesoin.pieces.deposer");
        assertThat(statut(get("/api/externe/v1/pieces-deposees"), deposer))
                .as("un scope demandé à l'émetteur mais non accordé par l'établissement n'ouvre rien").isEqualTo(403);

        List<String> journal = jdbc.queryForList("select precision_de_l_acte from journal_utilisation where etablissement = ? "
                + "and acte = 'APPELER_L_API_EXTERNE' order by survenu_a", String.class,
                situation.etablissement().code());
        assertThat(journal).anyMatch(entree -> entree.equals("client partenaire-alpha : GET /api/externe/v1/portail → 200"))
                .anyMatch(entree -> entree.endsWith("/reponse → 403"))
                .anyMatch(entree -> entree.endsWith("/messages → 200"));
    }

    @Test
    @DisplayName("cloisonnement : un client ne voit ni ne touche les orientations d'un autre établissement")
    void cloisonnement() throws Exception {
        PortailDEssai.Situation ailleurs = new PortailDEssai(mvc, jdbc, nouvelEtablissement()).preparer();
        String jeton = jeton(ALPHA, SECRET_ALPHA, "telesoin.demandes.lire telesoin.demandes.repondre");

        MockHttpServletResponse lu = executer(get("/api/externe/v1/portail"), jeton);
        assertThat(lu.getContentAsString(StandardCharsets.UTF_8)).contains(situation.orientation())
                .doesNotContain(ailleurs.orientation());
        assertThat(statut(post("/api/externe/v1/orientations/{o}/reponse", ailleurs.orientation())
                .content("{\"statut\":\"ACCEPTEE\"}"), jeton)).isEqualTo(404);
    }

    @Test
    @DisplayName("17.6 — le client du relevé obtient son jeton de l'émetteur et relève les horaires; un autre client non")
    void releveDesHoraires() throws Exception {
        MockHttpServletResponse releve = executer(get("/api/externe/v1/releve/horaires"),
                jeton(RELEVE, SECRET_RELEVE, "telesoin.horaires.relever"));
        assertThat(releve.getStatus()).as(releve.getContentAsString()).isEqualTo(200);
        JsonNode corps = JSON.readTree(releve.getContentAsString(StandardCharsets.UTF_8));
        assertThat(corps.get("format").asString()).isEqualTo("telesoin.releve-des-horaires");
        assertThat(corps.get("client").asString()).isEqualTo(RELEVE);
        assertThat(corps.get("etablissement").asString()).isEqualTo(situation.etablissement().code());

        assertThat(statut(get("/api/externe/v1/releve/horaires"), jeton(ALPHA, SECRET_ALPHA,
                "telesoin.demandes.lire"))).as("sans le scope du relevé").isEqualTo(403);
    }

    @Test
    @DisplayName("révoquer le client refuse aussitôt ses jetons encore valides chez l'émetteur")
    void revocation() throws Exception {
        String jeton = jeton(GAMMA, SECRET_GAMMA, "telesoin.demandes.lire");
        assertThat(statut(get("/api/externe/v1/portail"), jeton)).isEqualTo(200);

        MockHttpServletResponse revoque = mvc.perform(portail.comme(post(
                "/api/administration/clients-externes/{c}/revocation", gamma), PortailDEssai.ADMINISTRATION,
                "ROLE_TS_ADMINISTRATION").content("{\"motif\":\"Fin de l'entente\"}")).andReturn().getResponse();
        assertThat(revoque.getStatus()).as(revoque.getContentAsString()).isEqualTo(200);

        assertThat(statut(get("/api/externe/v1/portail"), jeton)).isEqualTo(401);
    }

    /** Enregistre un client du bac à sable pour l'établissement préparé, et rend son identifiant. */
    private String enregistrer(String client, List<String> scopes) throws Exception {
        MockHttpServletResponse enregistre = mvc.perform(portail.comme(post("/api/administration/clients-externes"),
                PortailDEssai.ADMINISTRATION, "ROLE_TS_ADMINISTRATION").content(JSON.writeValueAsString(Map.of(
                "identifiantDeClient", client, "compte", situation.compteDeService(), "scopes", scopes,
                "liaisonAuCertificat", false)))).andReturn().getResponse();
        assertThat(enregistre.getStatus()).as(enregistre.getContentAsString()).isEqualTo(201);
        return JSON.readTree(enregistre.getContentAsString()).get("identifiant").asString();
    }

    /** Un vrai jeton client_credentials du royaume du bac à sable. */
    private static String jeton(String client, String secret, String scopes) throws Exception {
        String formulaire = Map.of("grant_type", "client_credentials", "client_id", client, "client_secret", secret,
                "scope", scopes).entrySet().stream().map(champ -> champ.getKey() + "="
                + URLEncoder.encode(champ.getValue(), StandardCharsets.UTF_8)).collect(Collectors.joining("&"));
        try (HttpClient http = HttpClient.newHttpClient()) {
            HttpResponse<String> reponse = http.send(HttpRequest.newBuilder(URI.create(emetteur()
                            + "/protocol/openid-connect/token")).header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(formulaire)).build(), HttpResponse.BodyHandlers.ofString());
            JsonNode corps = JSON.readTree(reponse.body());
            assertThat(corps.has("access_token")).as(reponse.body()).isTrue();
            return corps.get("access_token").asString();
        }
    }

    private MockHttpServletResponse executer(MockHttpServletRequestBuilder requete, String jeton) throws Exception {
        return mvc.perform(requete.header("Authorization", "Bearer " + jeton).contentType(MediaType.APPLICATION_JSON))
                .andReturn().getResponse();
    }

    private int statut(MockHttpServletRequestBuilder requete, String jeton) throws Exception {
        return executer(requete, jeton).getStatus();
    }
}
