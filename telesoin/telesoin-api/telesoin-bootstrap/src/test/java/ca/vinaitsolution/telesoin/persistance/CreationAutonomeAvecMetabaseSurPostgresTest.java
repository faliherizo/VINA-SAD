package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.analytique.CompteDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.GenerateurDeMotsDePasse;
import ca.vinaitsolution.telesoin.domain.analytique.MotDePasseDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.NomDeCompteDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.RegistreDesComptesDeLecture;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

/**
 * Critère 11.3 (ADR-0139, US-531) — démonstration de création autonome avec un <strong>outil de BI réel</strong> :
 * Metabase, en conteneur, branché par sa seule configuration sur PostgreSQL avec un compte de lecture analytique
 * ouvert par l'application (ADR-0098). La question et le tableau de bord sont créés par l'API publique de l'outil —
 * les gestes que son écran enregistre —, sans développement côté Télésoin.
 *
 * <p>Ce que l'essai prouve : un outil du marché découvre seul les vues documentées, n'atteint aucune table source, et
 * ne lit que l'établissement du compte. Ce qu'il ne prouve pas : la compatibilité avec Power BI, outil propriétaire de
 * l'organisme, hors du poste (⛔).
 */
@DisplayName("Création autonome avec un outil de BI réel : Metabase sur le compte de lecture analytique (critère 11.3)")
class CreationAutonomeAvecMetabaseSurPostgresTest extends SurPostgresReel {

    /** Version exacte, publiée et datée : une démonstration se rejoue à l'identique. */
    static final String IMAGE = "metabase/metabase:v0.64.9";
    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static GenericContainer<?> metabase;

    @Autowired private JdbcTemplate jdbc;
    @Autowired private ConsulterLesReferentiels referentiels;
    @Autowired private RegistreDesComptesDeLecture registre;
    @Autowired private GenerateurDeMotsDePasse generateur;
    @Autowired private CloisonnementDeLaBase cloisonnement;

    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private String session;

    @AfterAll
    static void arreter() {
        if (metabase != null) {
            metabase.stop();
        }
    }

    @SuppressWarnings("resource") // arrêté après la classe, et par Testcontainers (Ryuk) à la sortie de la JVM
    private static String demarrerMetabase() {
        if (metabase == null) {
            metabase = new GenericContainer<>(DockerImageName.parse(IMAGE))
                    // L'hôte, où PostgreSQL publie son port, est joint par la passerelle de Docker (ADR-0131).
                    .withExtraHost("host.docker.internal", "host-gateway")
                    // Le compte de lecture est limité à 4 connexions (ADR-0098) : l'outil en garde 2 au plus.
                    .withEnv("MB_JDBC_DATA_WAREHOUSE_MAX_CONNECTION_POOL_SIZE", "2")
                    .withEnv("MB_ANON_TRACKING_ENABLED", "false")
                    .withEnv("MB_CHECK_FOR_UPDATES", "false")
                    .withExposedPorts(3000)
                    .waitingFor(Wait.forHttp("/api/health").forStatusCode(200)
                            .withStartupTimeout(Duration.ofMinutes(6)));
            metabase.start();
        }
        return "http://" + metabase.getHost() + ":" + metabase.getMappedPort(3000);
    }

    private UUID valeur(IdentifiantEtablissement ici, String type) {
        return referentiels.referentiel(ici, type).valeurs().getFirst().id().valeur();
    }

    private void demande(IdentifiantEtablissement ici, String etat) {
        jdbc.update("insert into demande_service (identifiant, etablissement, usager_id, service_valeur_id, "
                        + "provenance_valeur_id, priorite_valeur_id, objet, recue_a, equipe_id, etat, nature, "
                        + "version_du_cycle) values (?, ?, ?, ?, ?, ?, 'Soins de plaie', ?, ?, ?, 'NOUVELLE', 1)",
                UUID.randomUUID(), ici.code(), UUID.randomUUID(), valeur(ici, "service-offert"),
                valeur(ici, "provenance-de-demande"), valeur(ici, "priorite-de-demande"),
                Timestamp.valueOf(LocalDateTime.ofInstant(Instant.parse("2026-11-20T14:00:00Z"), ZoneOffset.UTC)),
                UUID.randomUUID(), etat);
    }

    private CompteDeLecture ouvrir(IdentifiantEtablissement ici, MotDePasseDeLecture motDePasse) {
        CompteDeLecture compte = CompteDeLecture.accorde(NomDeCompteDeLecture.pour(ici, "metabase"), ici,
                "exploitation.essai", Instant.parse("2026-11-26T14:00:00Z"));
        cloisonnement.contourner(MotifDeContournement.EXPLOITATION, () -> {
            registre.ouvrir(compte, motDePasse);
            return null;
        });
        return compte;
    }

    private JsonNode appeler(String methode, String adresse, Object corps) throws Exception {
        HttpResponse<String> reponse = envoyer(methode, adresse, corps);
        assertThat(reponse.statusCode()).as("%s %s : %s", methode, adresse, reponse.body()).isBetween(200, 299);
        return reponse.body().isBlank() ? JSON.nullNode() : JSON.readTree(reponse.body());
    }

    private HttpResponse<String> envoyer(String methode, String adresse, Object corps) throws Exception {
        HttpRequest.Builder requete = HttpRequest.newBuilder(URI.create(adresse)).timeout(Duration.ofMinutes(2))
                .header("Content-Type", "application/json")
                .method(methode, corps == null ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(corps), StandardCharsets.UTF_8));
        if (session != null) {
            requete.header("X-Metabase-Session", session);
        }
        return client.send(requete.build(), HttpResponse.BodyHandlers.ofString());
    }

    /** L'outil synchronise en arrière-plan : on attend que ses vues et leurs colonnes soient découvertes. */
    private JsonNode metadonnees(String racine, int base) throws Exception {
        Instant limite = Instant.now().plus(Duration.ofMinutes(3));
        JsonNode lues = JSON.nullNode();
        while (Instant.now().isBefore(limite)) {
            lues = appeler("GET", racine + "/api/database/" + base + "/metadata", null);
            for (JsonNode table : lues.get("tables")) {
                if ("demandes".equals(table.get("name").asString()) && table.get("fields").size() > 0) {
                    return lues;
                }
            }
            Thread.sleep(2_000);
        }
        throw new AssertionError("Metabase n'a pas découvert la vue analytique.demandes : " + lues);
    }

    @Test
    @DisplayName("Metabase découvre les vues, n'atteint aucune table, et crée question et tableau de bord sur l'établissement du compte")
    void creationAutonome() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantEtablissement ailleurs = nouvelEtablissement();
        demande(ici, "RECUE");
        demande(ici, "RECUE");
        demande(ici, "ANALYSEE");
        demande(ailleurs, "RECUE");
        demande(ailleurs, "FERMEE");
        MotDePasseDeLecture motDePasse = generateur.generer();
        CompteDeLecture compte = ouvrir(ici, motDePasse);
        String racine = demarrerMetabase();

        // Mise en service de l'outil, comme à son premier lancement.
        String jeton = appeler("GET", racine + "/api/session/properties", null).get("setup-token").asString();
        session = appeler("POST", racine + "/api/setup", Map.of("token", jeton,
                "user", Map.of("first_name", "Analyste", "last_name", "Établissement", "email", "analyste@example.org",
                        "password", "Analyse-" + UUID.randomUUID(), "site_name", "BI de l'établissement"),
                "prefs", Map.of("site_name", "BI de l'établissement", "site_locale", "fr", "allow_tracking", false)))
                .get("id").asString();

        // CE-01 : la base se branche par configuration : hôte, base, compte et mot de passe de lecture.
        int base = appeler("POST", racine + "/api/database", Map.of("engine", "postgres",
                "name", "Télésoin — vues analytiques", "is_full_sync", true,
                "details", Map.of("host", "host.docker.internal", "port", conteneur().getMappedPort(5432),
                        "dbname", conteneur().getDatabaseName(), "user", compte.nom().valeur(),
                        "password", motDePasse.valeur(), "ssl", false))).get("id").asInt();
        JsonNode modele = metadonnees(racine, base);

        // CE-02 : seules les vues analytiques documentées sont visibles; aucune table source, aucun secret.
        Map<String, JsonNode> tables = new TreeMap<>();
        for (JsonNode table : modele.get("tables")) {
            tables.put(table.get("schema").asString() + "." + table.get("name").asString(), table);
        }
        assertThat(tables.keySet()).contains("analytique.demandes", "analytique.occurrences",
                "analytique.services_rendus").allMatch(nom -> nom.startsWith("analytique."));
        JsonNode demandes = tables.get("analytique.demandes");
        Map<String, Integer> champs = new TreeMap<>();
        demandes.get("fields").forEach(champ -> champs.put(champ.get("name").asString(), champ.get("id").asInt()));
        assertThat(champs.keySet()).contains("etat", "usager", "heures_avant_premiere_intervention")
                .doesNotContain("usager_id", "nam", "nom", "prenom");

        // CE-03 : une question construite sans SQL — nombre de demandes par état, en barres.
        ObjectNode question = JSON.createObjectNode();
        question.put("name", "Demandes par état").put("display", "bar").putObject("visualization_settings");
        ObjectNode requete = question.putObject("dataset_query").put("database", base).put("type", "query");
        ObjectNode structuree = requete.putObject("query").put("source-table", demandes.get("id").asInt());
        structuree.putArray("aggregation").addArray().add("count");
        structuree.putArray("breakout").addArray().add("field").add(champs.get("etat")).addNull();
        int carte = appeler("POST", racine + "/api/card", question).get("id").asInt();
        assertThat(lignes(appeler("POST", racine + "/api/card/" + carte + "/query", Map.of())))
                .containsExactly("ANALYSEE=1", "RECUE=2");

        // CE-04 : un tableau de bord créé dans l'outil, qui porte la question et la rejoue.
        int tableau = appeler("POST", racine + "/api/dashboard", Map.of("name", "Suivi des demandes")).get("id").asInt();
        appeler("PUT", racine + "/api/dashboard/" + tableau, Map.of("dashcards", List.of(Map.of("id", -1,
                "card_id", carte, "row", 0, "col", 0, "size_x", 12, "size_y", 6))));
        JsonNode cartes = appeler("GET", racine + "/api/dashboard/" + tableau, null).get("dashcards");
        assertThat(cartes).hasSize(1);
        int dashcard = cartes.get(0).get("id").asInt();
        assertThat(lignes(appeler("POST", racine + "/api/dashboard/" + tableau + "/dashcard/" + dashcard + "/card/"
                + carte + "/query", Map.of()))).containsExactly("ANALYSEE=1", "RECUE=2");

        // CE-05 : même en SQL libre, l'outil n'atteint aucune table source : la base refuse.
        HttpResponse<String> libre = envoyer("POST", racine + "/api/dataset", Map.of("database", base, "type",
                "native", "native", Map.of("query", "select count(*) from public.demande_service")));
        assertThat(libre.statusCode()).isGreaterThanOrEqualTo(400);
        assertThat(JSON.readTree(libre.body()).path("status").asString()).isEqualTo("failed");
        assertThat(libre.body()).contains("permission denied for table demande_service");
    }

    private static List<String> lignes(JsonNode resultat) {
        assertThat(resultat.path("status").asString()).as(resultat.toString()).isEqualTo("completed");
        List<String> lues = new ArrayList<>();
        resultat.get("data").get("rows").forEach(ligne -> lues.add(ligne.get(0).asString() + "=" + ligne.get(1).asInt()));
        assertThat(Set.copyOf(lues)).hasSameSizeAs(lues);
        return lues;
    }
}
