package ca.vinaitsolution.telesoin.hebergement;

import static ca.vinaitsolution.telesoin.hebergement.BacASableDHebergement.DEMARRAGE;
import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.communication.JetonAccesMedia;
import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.EmetteurJetonLiveKit;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.MountableFile;

/**
 * Le serveur média en deux instances qui partagent leur état par Redis (Devis 17.5, ADR-0210, US-607).
 *
 * <p>Deux serveurs LiveKit, avec la configuration livrée ({@code media/livekit.yaml}) et Redis désigné par
 * l'environnement ({@code LIVEKIT_REDIS_ADDRESS}, {@code LIVEKIT_REDIS_PASSWORD}) — comme le profil
 * {@code grappe-media} du docker-compose et les valeurs Helm {@code media.repliques > 1}. Rien ne relie les deux
 * instances que Redis : ce que B sait d'une salle ouverte sur A, il l'a lu dans Redis. Un troisième serveur, sans
 * Redis, sert de témoin : il ne voit rien.
 *
 * <p>Le trafic média lui-même (ICE, UDP) n'est pas éprouvé ici : il suit la salle vers le nœud qui l'héberge, joint
 * directement par le poste, et dépend du réseau de l'hébergeur (⛔ E-10).
 */
@EssaiDIntegration
@Testcontainers(disabledWithoutDocker = true)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DisplayName("Serveur média en deux instances : salles, nœuds et jetons partagés par Redis (Devis 17.5, ADR-0210)")
class ServeurMediaEnGrappeSurRedisTest {

    private static final String IMAGE_REDIS = "redis:7.4-alpine";
    private static final String CLE = "cle-essai";
    private static final String SECRET = "secret-d-essai-du-serveur-media-sur-trente-deux-caracteres";
    private static final String MOT_DE_PASSE_REDIS = "redis-d-essai-du-serveur-media";
    private static final int SIGNALISATION = 7880;

    private Network reseau;
    private GenericContainer<?> redis;
    private GenericContainer<?> mediaA;
    private GenericContainer<?> mediaB;
    private GenericContainer<?> mediaSeul;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(30)).build();

    @BeforeAll
    @SuppressWarnings("resource") // arrêtés en fin de classe
    void demarrer() {
        reseau = Network.newNetwork();
        redis = new GenericContainer<>(IMAGE_REDIS).withNetwork(reseau).withNetworkAliases("redis-media")
                .withCommand("redis-server", "--requirepass", MOT_DE_PASSE_REDIS, "--save", "", "--appendonly", "no")
                .waitingFor(Wait.forLogMessage(".*Ready to accept connections.*", 1));
        redis.start();
        mediaA = serveurMedia(true);
        mediaB = serveurMedia(true);
        mediaSeul = serveurMedia(false);
        mediaA.start();
        mediaB.start();
        mediaSeul.start();
    }

    /** LiveKit avec la configuration livrée; Redis désigné par l'environnement, comme au docker-compose et au chart. */
    @SuppressWarnings("resource") // arrêté par l'appelant
    private GenericContainer<?> serveurMedia(boolean enGrappe) {
        GenericContainer<?> media = new GenericContainer<>(ServeurMediaEnTlsTest.IMAGE_LIVEKIT).withNetwork(reseau)
                .withCopyFileToContainer(MountableFile.forHostPath(Path.of("../../media/livekit.yaml")),
                        "/etc/livekit.yaml")
                .withEnv("LIVEKIT_KEYS", CLE + ": " + SECRET)
                .withCommand("--config", "/etc/livekit.yaml", "--node-ip", "127.0.0.1")
                .withExposedPorts(SIGNALISATION)
                .waitingFor(Wait.forLogMessage(".*starting LiveKit server.*", 1).withStartupTimeout(DEMARRAGE));
        if (enGrappe) {
            media.withEnv("LIVEKIT_REDIS_ADDRESS", "redis-media:6379")
                    .withEnv("LIVEKIT_REDIS_PASSWORD", MOT_DE_PASSE_REDIS);
        }
        return media;
    }

    @AfterAll
    void arreter() {
        for (GenericContainer<?> conteneur : new GenericContainer<?>[] {mediaSeul, mediaB, mediaA, redis}) {
            if (conteneur != null) {
                conteneur.stop();
            }
        }
        if (reseau != null) {
            reseau.close();
        }
    }

    private static String origine(GenericContainer<?> media) {
        return "http://" + media.getHost() + ":" + media.getMappedPort(SIGNALISATION);
    }

    /** Jeton d'administration de LiveKit (création, liste et suppression des salles), signé du secret partagé. */
    private static String jetonDAdministration() throws Exception {
        SignedJWT jeton = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), new JWTClaimsSet.Builder()
                .issuer(CLE).subject("essai-grappe").expirationTime(Date.from(Instant.now().plusSeconds(300)))
                .claim("video", Map.of("roomCreate", true, "roomList", true, "roomAdmin", true)).build());
        jeton.sign(new MACSigner(SECRET.getBytes(StandardCharsets.UTF_8)));
        return jeton.serialize();
    }

    private HttpResponse<String> salles(GenericContainer<?> media, String methode, String corps) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create(origine(media) + "/twirp/livekit.RoomService/" + methode))
                .header("Authorization", "Bearer " + jetonDAdministration())
                .header("Content-Type", "application/json").timeout(Duration.ofSeconds(30))
                .POST(HttpRequest.BodyPublishers.ofString(corps)).build(), HttpResponse.BodyHandlers.ofString());
    }

    private String listeDesSalles(GenericContainer<?> media) throws Exception {
        HttpResponse<String> reponse = salles(media, "ListRooms", "{}");
        assertThat(reponse.statusCode()).isEqualTo(200);
        return reponse.body();
    }

    private static String nouvelleSalle() {
        return "appel-" + UUID.randomUUID();
    }

    @Test
    @DisplayName("les deux instances s'inscrivent au même registre des nœuds, le témoin sans Redis n'y est pas")
    void registreDesNoeuds() throws Exception {
        String noeuds = redis.execInContainer("redis-cli", "-a", MOT_DE_PASSE_REDIS, "--no-auth-warning",
                "hlen", "nodes").getStdout().trim();

        assertThat(noeuds).isEqualTo("2");
    }

    @Test
    @DisplayName("une salle ouverte sur A est vue de B, et fermée sur B pour A; le témoin sans Redis ne la voit pas")
    void sallePartagee() throws Exception {
        String salle = nouvelleSalle();
        assertThat(salles(mediaA, "CreateRoom", "{\"name\":\"" + salle + "\"}").statusCode()).isEqualTo(200);

        assertThat(listeDesSalles(mediaB)).contains(salle);
        assertThat(listeDesSalles(mediaSeul)).as("sans Redis, chaque serveur ne connaît que ses salles")
                .doesNotContain(salle);

        assertThat(salles(mediaB, "DeleteRoom", "{\"room\":\"" + salle + "\"}").statusCode()).isEqualTo(200);
        assertThat(listeDesSalles(mediaA)).as("fermée sur B, la salle ne l'est plus sur A").doesNotContain(salle);
    }

    @Test
    @DisplayName("le jeton qu'émet l'API pour une salle ouverte sur A est admis par l'une et l'autre instance")
    void jetonDeLApiAdmisPartout() throws Exception {
        String salle = nouvelleSalle();
        assertThat(salles(mediaA, "CreateRoom", "{\"name\":\"" + salle + "\"}").statusCode()).isEqualTo(200);
        JetonAccesMedia jeton = new EmetteurJetonLiveKit(CLE, SECRET, "ws://media", Clock.systemUTC())
                .emettrePourLaSalle(salle, "intervenante-essai", true);

        for (GenericContainer<?> media : new GenericContainer<?>[] {mediaA, mediaB}) {
            HttpResponse<String> validation = client.send(HttpRequest.newBuilder(URI.create(origine(media)
                            + "/rtc/validate?access_token=" + URLEncoder.encode(jeton.jeton(), StandardCharsets.UTF_8)))
                    .timeout(Duration.ofSeconds(30)).GET().build(), HttpResponse.BodyHandlers.ofString());
            assertThat(validation.statusCode()).as("validation du jeton sur " + origine(media)).isEqualTo(200);
        }
    }
}
