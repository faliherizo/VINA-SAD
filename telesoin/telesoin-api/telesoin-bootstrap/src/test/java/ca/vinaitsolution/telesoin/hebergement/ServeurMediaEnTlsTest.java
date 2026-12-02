package ca.vinaitsolution.telesoin.hebergement;

import static ca.vinaitsolution.telesoin.hebergement.BacASableDHebergement.DEMARRAGE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import ca.vinaitsolution.telesoin.hebergement.BacASableDHebergement.CertificatsDEssai;
import ca.vinaitsolution.telesoin.infrastructure.transport.AutoriteDesLiensInternes;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import javax.net.ssl.SSLHandshakeException;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.MountableFile;

/**
 * L'API du serveur média joint en TLS (Devis 16.9, ADR-0131, US-511) : LiveKit, avec la configuration livrée
 * ({@code media/livekit.yaml}), n'écoute en HTTP que sur sa boucle locale ({@code --bind 127.0.0.1}); le relais TLS
 * livré, dans son espace réseau, ouvre le 7443. Essai de contrat minimal : l'API Twirp ({@code RoomService}) répond
 * à un client qui vérifie le certificat et le nom; le clair et les certificats d'autre provenance sont refusés.
 *
 * <p>L'API de Télésoin n'appelle pas l'API du serveur média : elle signe les jetons que le navigateur lui présente. Ce
 * port porte la signalisation des navigateurs (voie {@code /rtc}) et l'API d'administration : c'est lui qu'on chiffre.
 */
@EssaiDIntegration
@Testcontainers(disabledWithoutDocker = true)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DisplayName("Serveur média (LiveKit) : API et signalisation en TLS vérifié, clair refusé (Devis 16.9, ADR-0131)")
class ServeurMediaEnTlsTest {

    static final String IMAGE_LIVEKIT = "livekit/livekit-server:v1.9";
    private static final String CLE = "cle-essai";
    private static final String SECRET = "secret-d-essai-du-serveur-media-sur-trente-deux-caracteres";
    private static final int CLAIR = 7880;
    private static final int TLS = 7443;
    private static final int TLS_AUTRE_NOM = 7444;

    private Network reseau;
    private GenericContainer<?> outillage;
    private GenericContainer<?> media;
    private GenericContainer<?> relais;
    private GenericContainer<?> relaisAutreNom;
    private HttpClient client;
    private HttpClient clientDuCertificatAutreNom;
    private HttpClient clientDUneAutreAutorite;

    @BeforeAll
    @SuppressWarnings("resource") // arrêtés en fin de classe
    void demarrer() throws Exception {
        reseau = Network.newNetwork();
        outillage = BacASableDHebergement.outillage(reseau);
        outillage.start();
        CertificatsDEssai certificats = BacASableDHebergement.certificats(outillage, "media");
        CertificatsDEssai autres = BacASableDHebergement.certificats(outillage, "media");
        CertificatsDEssai autreNom = BacASableDHebergement.certificats(outillage, true, "autre-service");
        media = serveurMedia(reseau, CLE, SECRET).withExposedPorts(CLAIR, TLS, TLS_AUTRE_NOM);
        media.start();
        relais = BacASableDHebergement.relaisTlsDeService(media, certificats, TLS, CLAIR);
        relais.start();
        relaisAutreNom = BacASableDHebergement.relaisTlsDeService(media, autreNom, TLS_AUTRE_NOM, CLAIR);
        relaisAutreNom.start();
        clientDuCertificatAutreNom = HttpClient.newBuilder().sslContext(autorite(autreNom.autorite()).contexte())
                .connectTimeout(Duration.ofSeconds(30)).build();
        client = HttpClient.newBuilder().sslContext(autorite(certificats.autorite()).contexte())
                .connectTimeout(Duration.ofSeconds(30)).build();
        clientDUneAutreAutorite = HttpClient.newBuilder().sslContext(autorite(autres.autorite()).contexte())
                .connectTimeout(Duration.ofSeconds(30)).build();
    }

    /** LiveKit avec la configuration livrée, HTTP sur la boucle locale seulement, comme dans le docker-compose. */
    @SuppressWarnings("resource") // arrêté par l'appelant
    static GenericContainer<?> serveurMedia(Network reseau, String cle, String secret) {
        return new GenericContainer<>(IMAGE_LIVEKIT).withNetwork(reseau).withNetworkAliases("media")
                .withCopyFileToContainer(MountableFile.forHostPath(Path.of("../../media/livekit.yaml")),
                        "/etc/livekit.yaml")
                .withEnv("LIVEKIT_KEYS", cle + ": " + secret)
                .withCommand("--config", "/etc/livekit.yaml", "--bind", "127.0.0.1")
                .waitingFor(Wait.forLogMessage(".*starting LiveKit server.*", 1).withStartupTimeout(DEMARRAGE));
    }

    @AfterAll
    void arreter() {
        for (GenericContainer<?> conteneur : new GenericContainer<?>[] {relaisAutreNom, relais, media, outillage}) {
            if (conteneur != null) {
                conteneur.stop();
            }
        }
        if (reseau != null) {
            reseau.close();
        }
    }

    private static AutoriteDesLiensInternes autorite(byte[] pem) throws IOException {
        Path fichier = Files.createTempFile("autorite-media", ".crt");
        Files.write(fichier, pem);
        fichier.toFile().deleteOnExit();
        return AutoriteDesLiensInternes.depuis(fichier);
    }

    /** Jeton d'administration de LiveKit (droit « roomList »), signé du secret partagé. */
    private static String jetonDAdministration() throws Exception {
        SignedJWT jeton = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), new JWTClaimsSet.Builder()
                .issuer(CLE).subject("essai-contrat").expirationTime(Date.from(Instant.now().plusSeconds(300)))
                .claim("video", Map.of("roomList", true)).build());
        jeton.sign(new MACSigner(SECRET.getBytes(StandardCharsets.UTF_8)));
        return jeton.serialize();
    }

    private HttpRequest listeDesSalles(String origine) throws Exception {
        return HttpRequest.newBuilder(URI.create(origine + "/twirp/livekit.RoomService/ListRooms"))
                .header("Authorization", "Bearer " + jetonDAdministration())
                .header("Content-Type", "application/json")
                .timeout(Duration.ofSeconds(30))
                .POST(HttpRequest.BodyPublishers.ofString("{}")).build();
    }

    @Test
    @DisplayName("l'API du serveur média répond en TLS à un client qui vérifie le certificat et le nom")
    void apiParTls() throws Exception {
        HttpResponse<String> reponse = client.send(listeDesSalles("https://localhost:" + media.getMappedPort(TLS)),
                HttpResponse.BodyHandlers.ofString());

        assertThat(reponse.statusCode()).isEqualTo(200);
        assertThat(reponse.version()).isNotNull();
        assertThat(client.send(HttpRequest.newBuilder(URI.create("https://localhost:" + media.getMappedPort(TLS)))
                .GET().build(), HttpResponse.BodyHandlers.ofString()).body()).isEqualTo("OK");
    }

    @Test
    @DisplayName("sans jeton signé, l'API du serveur média refuse, même en TLS")
    void sansJeton() throws Exception {
        HttpResponse<String> reponse = client.send(HttpRequest.newBuilder(URI.create(
                        "https://localhost:" + media.getMappedPort(TLS) + "/twirp/livekit.RoomService/ListRooms"))
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString("{}")).build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(reponse.statusCode()).isEqualTo(401);
    }

    @Test
    @DisplayName("le port HTTP en clair n'est plus joignable du réseau : seul le 7443 (TLS) répond")
    void clairFerme() throws Exception {
        ExecResult clair = outillage.execInContainer("sh", "-c", "nc -z -w 5 media " + CLAIR);
        ExecResult chiffre = outillage.execInContainer("sh", "-c", "nc -z -w 5 media " + TLS);

        assertThat(clair.getExitCode()).as("port en clair joignable depuis le réseau de la pile").isNotZero();
        assertThat(chiffre.getExitCode()).isZero();
        assertThatThrownBy(() -> client.send(listeDesSalles("http://localhost:" + media.getMappedPort(CLAIR)),
                HttpResponse.BodyHandlers.ofString())).isInstanceOf(IOException.class);
    }

    @Test
    @DisplayName("HTTP en clair sur le port TLS n'obtient aucune réponse de l'API")
    void clairSurLePortTls() {
        assertThatThrownBy(() -> client.send(listeDesSalles("http://localhost:" + media.getMappedPort(TLS)),
                HttpResponse.BodyHandlers.ofString())).isInstanceOf(IOException.class);
    }

    @Test
    @DisplayName("un certificat d'une autre autorité est refusé par le client")
    void autoriteInconnue() {
        assertThatThrownBy(() -> clientDUneAutreAutorite.send(
                listeDesSalles("https://localhost:" + media.getMappedPort(TLS)), HttpResponse.BodyHandlers.ofString()))
                .isInstanceOf(SSLHandshakeException.class);
    }

    @Test
    @DisplayName("un certificat de la bonne autorité, mais pour un autre nom, est refusé (vérification du nom)")
    void nomAbsentDuCertificat() {
        assertThatThrownBy(() -> clientDuCertificatAutreNom.send(
                listeDesSalles("https://localhost:" + media.getMappedPort(TLS_AUTRE_NOM)),
                HttpResponse.BodyHandlers.ofString()))
                .isInstanceOf(SSLHandshakeException.class).hasStackTraceContaining("localhost");
    }
}
