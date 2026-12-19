package ca.vinaitsolution.telesoin.communication;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.communication.CanalCommunication;
import ca.vinaitsolution.telesoin.domain.communication.EnvoiNotification;
import ca.vinaitsolution.telesoin.domain.communication.PasserelleDEnvoi.ResultatEnvoi;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import ca.vinaitsolution.telesoin.infrastructure.communication.PasserelleCourrielSmtp;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

/**
 * Le courriel des notifications remis à un vrai relais SMTP (ADR-0059, ADR-0095) : Mailpit, la boîte de la
 * surcharge {@code docker-compose.courriel.yml}, dans l'image qu'elle épingle. Les essais de la passerelle n'en
 * voyaient qu'un espion; celui-ci prouve que le message part, arrive, et porte l'expéditeur, le destinataire et le
 * texte attendus — et qu'un relais injoignable donne un échec nommé, jamais une exception qui remonte.
 */
@EssaiDIntegration
@EnabledIf("dockerDisponible")
@DisplayName("Courriel des notifications remis à un relais SMTP réel, Mailpit (ADR-0059, ADR-0095)")
class CourrielParMailpitTest {

    private static final String IMAGE = "axllent/mailpit:v1.34.1";
    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    @SuppressWarnings("resource")
    private static final GenericContainer<?> MAILPIT = new GenericContainer<>(DockerImageName.parse(IMAGE))
            .withExposedPorts(1025, 8025)
            .waitingFor(Wait.forHttp("/readyz").forPort(8025));

    static boolean dockerDisponible() {
        return DockerClientFactory.instance().isDockerAvailable();
    }

    @BeforeAll
    static void demarrer() {
        MAILPIT.start();
    }

    @AfterAll
    static void arreter() {
        MAILPIT.stop();
    }

    private static JavaMailSenderImpl relais(int port) {
        JavaMailSenderImpl relais = new JavaMailSenderImpl();
        relais.setHost(MAILPIT.getHost());
        relais.setPort(port);
        relais.getJavaMailProperties().put("mail.smtp.connectiontimeout", "5000");
        relais.getJavaMailProperties().put("mail.smtp.timeout", "5000");
        return relais;
    }

    private static EnvoiNotification envoi(String destinataire) {
        return new EnvoiNotification(UUID.randomUUID(), IdentifiantUsager.de("11111111-1111-4111-8111-111111111111"),
                IdentifiantEtablissement.capitaleNationale(), CanalCommunication.COURRIEL, destinataire,
                "Votre mesure n'a pas encore été reçue.", false, Instant.parse("2027-11-15T17:00:00Z"), false);
    }

    @Test
    @DisplayName("le message part, arrive dans la boîte avec son expéditeur, son destinataire et son texte")
    void remis() throws Exception {
        PasserelleCourrielSmtp passerelle = new PasserelleCourrielSmtp(relais(MAILPIT.getMappedPort(1025)),
                "telesoin@demonstration.invalid");

        ResultatEnvoi resultat = passerelle.envoyer(envoi("louise.tremblay@exemple.invalid"));

        assertThat(resultat).isEqualTo(ResultatEnvoi.aboutit());
        JsonNode boite = lire("/api/v1/messages");
        assertThat(boite.get("total").asInt()).isEqualTo(1);
        JsonNode message = boite.get("messages").get(0);
        assertThat(message.get("From").get("Address").asString()).isEqualTo("telesoin@demonstration.invalid");
        assertThat(message.get("To").get(0).get("Address").asString()).isEqualTo("louise.tremblay@exemple.invalid");
        JsonNode complet = lire("/api/v1/message/" + message.get("ID").asString());
        assertThat(complet.get("Text").asString()).contains("Votre mesure n'a pas encore été reçue.")
                .contains("Ce message est automatique");
    }

    @Test
    @DisplayName("un relais injoignable donne un échec nommé, sans exception")
    void relaisInjoignable() {
        PasserelleCourrielSmtp passerelle = new PasserelleCourrielSmtp(relais(1), "telesoin@demonstration.invalid");

        ResultatEnvoi resultat = passerelle.envoyer(envoi("louise.tremblay@exemple.invalid"));

        assertThat(resultat.remis()).isFalse();
        assertThat(resultat.motifDEchec()).isNotBlank();
    }

    private static JsonNode lire(String chemin) throws Exception {
        URI adresse = URI.create("http://" + MAILPIT.getHost() + ":" + MAILPIT.getMappedPort(8025) + chemin);
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpResponse<String> reponse = client.send(HttpRequest.newBuilder(adresse).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            assertThat(reponse.statusCode()).isEqualTo(200);
            return JSON.readTree(reponse.body());
        }
    }
}
