package ca.vinaitsolution.telesoin.infrastructure.pdf;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

/**
 * veraPDF, le validateur de référence de la PDF Association, en conteneur (ADR-0099) : l'image
 * {@code verapdf/rest} sert {@code POST /api/validate/{profil}} et rend un rapport JSON règle par règle.
 *
 * <p>L'image n'existe que pour amd64 : sur un poste ARM, elle tourne émulée et démarre en une à deux minutes, d'où
 * l'attente généreuse.
 */
public final class ValidateurVeraPdf implements AutoCloseable {

    /** Une règle de la norme que le document enfreint, telle que veraPDF la nomme. */
    public record NonConformite(String clause, int essai, String description, int echecs) {
    }

    /** Le verdict de veraPDF : conforme, et sinon les règles enfreintes. */
    public record Rapport(String profil, boolean conforme, int reglesVerifiees, List<NonConformite> nonConformites) {
    }

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();

    private final GenericContainer<?> conteneur;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    public ValidateurVeraPdf() {
        conteneur = new GenericContainer<>(DockerImageName.parse("verapdf/rest:latest"))
                .withExposedPorts(8080)
                .waitingFor(Wait.forHttp("/api/info").forStatusCode(200).withStartupTimeout(Duration.ofMinutes(4)));
        conteneur.start();
    }

    /**
     * Soumet le document au profil donné ({@code 2b} pour PDF/A-2b).
     */
    public Rapport valider(byte[] pdf, String profil) throws IOException, InterruptedException {
        String frontiere = "----telesoin-" + UUID.randomUUID();
        ByteArrayOutputStream corps = new ByteArrayOutputStream();
        corps.writeBytes(("--" + frontiere + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"document.pdf\""
                + "\r\nContent-Type: application/pdf\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        corps.writeBytes(pdf);
        corps.writeBytes(("\r\n--" + frontiere + "--\r\n").getBytes(StandardCharsets.UTF_8));
        HttpRequest requete = HttpRequest.newBuilder(URI.create("http://%s:%d/api/validate/%s"
                        .formatted(conteneur.getHost(), conteneur.getMappedPort(8080), profil)))
                .timeout(Duration.ofMinutes(3))
                .header("Accept", "application/json")
                .header("Content-Type", "multipart/form-data; boundary=" + frontiere)
                .POST(HttpRequest.BodyPublishers.ofByteArray(corps.toByteArray()))
                .build();
        HttpResponse<String> reponse = client.send(requete, HttpResponse.BodyHandlers.ofString());
        if (reponse.statusCode() != 200) {
            throw new IllegalStateException("veraPDF a répondu " + reponse.statusCode() + " : " + reponse.body());
        }
        return rapport(JSON.readTree(reponse.body()));
    }

    private static Rapport rapport(JsonNode racine) {
        JsonNode resultat = racine.path("report").path("jobs").path(0).path("validationResult");
        if (resultat.isArray()) {
            resultat = resultat.path(0);
        }
        List<NonConformite> nonConformites = new ArrayList<>();
        for (JsonNode regle : resultat.path("details").path("ruleSummaries")) {
            nonConformites.add(new NonConformite(regle.path("clause").asString(), regle.path("testNumber").asInt(),
                    regle.path("description").asString(), regle.path("failedChecks").asInt()));
        }
        JsonNode details = resultat.path("details");
        return new Rapport(resultat.path("profileName").asString(), resultat.path("compliant").asBoolean(),
                details.path("passedRules").asInt() + details.path("failedRules").asInt(), nonConformites);
    }

    @Override
    public void close() {
        conteneur.stop();
    }
}
