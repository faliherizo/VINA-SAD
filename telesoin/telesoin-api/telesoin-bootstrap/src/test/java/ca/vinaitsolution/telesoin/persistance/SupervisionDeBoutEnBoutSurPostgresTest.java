package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.incident.GraviteDIncident;
import ca.vinaitsolution.telesoin.domain.incident.IncidentDExploitation;
import ca.vinaitsolution.telesoin.domain.incident.SourceDIncidents;
import ca.vinaitsolution.telesoin.domain.partage.FenetreTemporelle;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.Transferable;
import org.testcontainers.utility.DockerImageName;

/**
 * ADR-0100 — la chaîne de supervision de bout en bout, sans simulation : un <strong>Alertmanager réel</strong>
 * (image {@code prom/alertmanager}, Testcontainers) reçoit une alerte de la forme que Prometheus lui envoie, la
 * groupe et la notifie au récepteur webhook de l'API démarrée, sous son jeton porteur; le signal arrive au registre
 * des incidents sur PostgreSQL, puis la résolution le clôt. Le format version 4 du webhook est donc éprouvé tel
 * qu'Alertmanager le produit, et non tel qu'on le suppose.
 *
 * <p>Le refus sans jeton ou avec celui du collecteur de métriques est éprouvé sur le même serveur réel.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "telesoin.supervision.jeton=" + SupervisionDeBoutEnBoutSurPostgresTest.JETON_DES_METRIQUES)
@DisplayName("Supervision de bout en bout : Alertmanager réel → récepteur → PostgreSQL (ADR-0100)")
class SupervisionDeBoutEnBoutSurPostgresTest extends SurPostgresReel {

    static final String JETON_DES_METRIQUES = "jeton-de-metriques-d-essai";
    private static final String JETON = "jeton-d-alertmanager-d-essai";
    private static final String ADRESSE = "/api/supervision/alertmanager";

    private static GenericContainer<?> alertmanager;

    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    @LocalServerPort private int port;
    @Autowired private SourceDIncidents source;

    @DynamicPropertySource
    static void ecouteJoignableDAlertmanager(DynamicPropertyRegistry registre) {
        EcouteJoignableDesConteneurs.inscrire(registre);
    }

    @AfterAll
    static void arreter() {
        if (alertmanager != null) {
            alertmanager.stop();
        }
    }

    private void demarrerAlertmanager() {
        String configuration = """
                route:
                  receiver: telesoin
                  group_by: ['alertname', 'instance']
                  group_wait: 1s
                  group_interval: 1s
                  repeat_interval: 1h
                receivers:
                  - name: telesoin
                    webhook_configs:
                      - url: http://host.docker.internal:%d%s
                        send_resolved: true
                        http_config:
                          authorization:
                            type: Bearer
                            credentials: %s
                """.formatted(port, ADRESSE, JETON);
        alertmanager = new GenericContainer<>(DockerImageName.parse("prom/alertmanager:v0.28.1"))
                // L'hôte est joint par la passerelle de Docker, et non par Testcontainers.exposeHostPorts : ce dernier
                // est global à la JVM et empêche ensuite tout conteneur à espace réseau partagé (relais TLS, ADR-0131).
                .withExtraHost("host.docker.internal", "host-gateway")
                .withCopyToContainer(Transferable.of(configuration), "/etc/alertmanager/alertmanager.yml")
                .withExposedPorts(9093)
                .waitingFor(Wait.forHttp("/-/ready").forStatusCode(200).withStartupTimeout(Duration.ofMinutes(2)));
        alertmanager.start();
    }

    private HttpResponse<String> poster(String adresse, String jeton, String corps) throws Exception {
        HttpRequest.Builder requete = HttpRequest.newBuilder(URI.create(adresse))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(corps, StandardCharsets.UTF_8));
        if (jeton != null) {
            requete.header("Authorization", "Bearer " + jeton);
        }
        return client.send(requete.build(), HttpResponse.BodyHandlers.ofString());
    }

    private void annoncerAAlertmanager(String alerteNommee, Instant debut, Instant fin) throws Exception {
        String alerte = """
                [{"labels": {"alertname": "%s", "gravite": "P2", "instance": "api-1:8080", "job": "telesoin-api"},
                  "annotations": {"resume": "Une instance de l'API ne répond plus au collecteur."},
                  "startsAt": "%s"%s}]""".formatted(alerteNommee, debut,
                fin == null ? "" : ", \"endsAt\": \"%s\"".formatted(fin));
        HttpResponse<String> reponse = poster("http://%s:%d/api/v2/alerts".formatted(alertmanager.getHost(),
                alertmanager.getMappedPort(9093)), null, alerte);
        assertThat(reponse.statusCode()).as(reponse.body()).isEqualTo(200);
    }

    // 180 s et non 60 : sous la charge de la passe complète, le webhook répond lentement et Alertmanager reprend
    // son envoi avec un délai croissant — la notification de rétablissement arrivait après 60 s. L'attente cesse
    // dès que la condition est remplie : une exécution normale n'est pas plus longue.
    private static <T> T attendre(Supplier<T> lecture, java.util.function.Predicate<T> condition) throws Exception {
        Instant limite = Instant.now().plus(Duration.ofSeconds(180));
        T valeur = lecture.get();
        while (!condition.test(valeur) && Instant.now().isBefore(limite)) {
            Thread.sleep(500);
            valeur = lecture.get();
        }
        return valeur;
    }

    private List<IncidentDExploitation> incidentsDe(String alerte, Instant debut) {
        return source.survenusPendant(new FenetreTemporelle(debut.minusSeconds(60), debut.plusSeconds(3600)))
                .stream().filter(incident -> incident.alerte().equals(alerte)).toList();
    }

    @Test
    @DisplayName("sans jeton, ou avec celui du collecteur de métriques : 401, rien n'est consigné")
    void refusSansLeBonJeton() throws Exception {
        String adresse = "http://localhost:%d%s".formatted(port, ADRESSE);
        String corps = "{\"version\": \"4\", \"alerts\": []}";

        assertThat(poster(adresse, null, corps).statusCode()).isEqualTo(401);
        assertThat(poster(adresse, JETON_DES_METRIQUES, corps).statusCode()).isEqualTo(401);
        HttpResponse<String> accepte = poster(adresse, JETON, corps);
        assertThat(accepte.statusCode()).isEqualTo(200);
        assertThat(accepte.body()).contains("\"consignees\":0");
    }

    @Test
    @DisplayName("Alertmanager notifie le déclenchement puis la résolution; l'incident se lit rétabli, gravité P2")
    void alertmanagerReel() throws Exception {
        demarrerAlertmanager();
        // Un nom propre à l'essai : la base est partagée par les autres essais de la construction.
        String instance = "TelesoinInstanceInjoignable-" + UUID.randomUUID().toString().substring(0, 8);
        Instant debut = Instant.now().minusSeconds(120).truncatedTo(ChronoUnit.SECONDS);

        annoncerAAlertmanager(instance, debut, null);
        List<IncidentDExploitation> declenche = attendre(() -> incidentsDe(instance, debut),
                incidents -> !incidents.isEmpty());
        assertThat(declenche).as("notification du déclenchement reçue").isNotEmpty();
        assertThat(declenche.getFirst().estEnCours()).isTrue();

        Instant fin = Instant.now().minusSeconds(5).truncatedTo(ChronoUnit.SECONDS);
        annoncerAAlertmanager(instance, debut, fin);
        List<IncidentDExploitation> retabli = attendre(() -> incidentsDe(instance, debut),
                incidents -> !incidents.isEmpty() && !incidents.getFirst().estEnCours());

        assertThat(retabli).singleElement().satisfies(incident -> {
            assertThat(incident.gravite()).isEqualTo(GraviteDIncident.P2);
            assertThat(incident.debutA()).isEqualTo(debut);
            assertThat(incident.retabliA()).isPresent();
            assertThat(incident.resume()).isEqualTo("Une instance de l'API ne répond plus au collecteur.");
            assertThat(incident.notifications()).isEqualTo(2);
        });
    }
}
