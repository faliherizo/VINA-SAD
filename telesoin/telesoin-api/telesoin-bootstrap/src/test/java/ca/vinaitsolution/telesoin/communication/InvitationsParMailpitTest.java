package ca.vinaitsolution.telesoin.communication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.usager.LangueDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.MessageDInvitation;
import ca.vinaitsolution.telesoin.domain.usager.PartDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.RemiseNonAboutie;
import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import ca.vinaitsolution.telesoin.infrastructure.communication.MessagerieDesInvitationsParCourriel;
import ca.vinaitsolution.telesoin.infrastructure.communication.MessagerieDesInvitationsParTextoSimule;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Optional;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

/**
 * Les invitations au portail remises à un vrai relais SMTP (US-644) : Mailpit, la boîte de démonstration de la
 * surcharge {@code docker-compose.courriel.yml}. Le courriel du lien y arrive en texte brut et en HTML; le texto simulé
 * y arrive au numéro, sur un domaine réservé, et ne part vers aucun opérateur.
 */
@EssaiDIntegration
@EnabledIf("dockerDisponible")
@DisplayName("Invitations au portail remises à un relais SMTP réel, Mailpit (US-644)")
class InvitationsParMailpitTest {

    private static final String IMAGE = "axllent/mailpit:v1.34.1";
    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String LIEN = "https://telesoin.demonstration.invalid/activation#jeton=Q2hhcHRlcl82NDQ";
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

    @BeforeEach
    void viderLaBoite() throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            client.send(HttpRequest.newBuilder(adresse("/api/v1/messages")).DELETE().build(),
                    HttpResponse.BodyHandlers.discarding());
        }
    }

    private static JavaMailSenderImpl relais(int port) {
        JavaMailSenderImpl relais = new JavaMailSenderImpl();
        relais.setHost(MAILPIT.getHost());
        relais.setPort(port);
        relais.getJavaMailProperties().put("mail.smtp.connectiontimeout", "5000");
        relais.getJavaMailProperties().put("mail.smtp.timeout", "5000");
        return relais;
    }

    @Test
    @DisplayName("le courriel du lien arrive au courriel de la fiche, en texte brut et en HTML, sans le code")
    void courriel() throws Exception {
        new MessagerieDesInvitationsParCourriel(relais(MAILPIT.getMappedPort(1025)), "telesoin@demonstration.invalid")
                .remettre(new MessageDInvitation("rita.tremblay@exemple.invalid", LangueDeLInvitation.FRANCAIS,
                        PartDeLInvitation.LIEN, LIEN, Optional.of("portail@cisss.demonstration.invalid")));

        JsonNode message = lire("/api/v1/messages").get("messages").get(0);
        assertThat(message.get("From").get("Address").asString()).isEqualTo("portail@cisss.demonstration.invalid");
        assertThat(message.get("To").get(0).get("Address").asString()).isEqualTo("rita.tremblay@exemple.invalid");
        assertThat(message.get("Subject").asString()).isEqualTo("Votre invitation au portail VINA Télésoin");
        JsonNode complet = lire("/api/v1/message/" + message.get("ID").asString());
        assertThat(complet.get("Text").asString()).contains(LIEN).contains("jamais envoyé par courriel");
        assertThat(complet.get("HTML").asString()).contains("lang=\"fr-CA\"").contains("href=\"" + LIEN + "\"");
    }

    @Test
    @DisplayName("le texto simulé du code arrive dans la boîte, au numéro, sur un domaine réservé")
    void textoSimule() throws Exception {
        new MessagerieDesInvitationsParTextoSimule(relais(MAILPIT.getMappedPort(1025)),
                "telesoin@demonstration.invalid").remettre(new MessageDInvitation("418 555-0142",
                LangueDeLInvitation.FRANCAIS, PartDeLInvitation.CODE, "K7PQ3MZD", Optional.empty()));

        JsonNode message = lire("/api/v1/messages").get("messages").get(0);
        assertThat(message.get("To").get(0).get("Address").asString()).isEqualTo("4185550142@textos.demonstration.invalid");
        JsonNode complet = lire("/api/v1/message/" + message.get("ID").asString());
        assertThat(complet.get("Text").asString()).contains("K7PQ3MZD").doesNotContain("activation#jeton");
    }

    @Test
    @DisplayName("un relais injoignable donne une remise non aboutie, typée")
    void relaisInjoignable() {
        assertThatThrownBy(() -> new MessagerieDesInvitationsParCourriel(relais(1), "telesoin@demonstration.invalid")
                .remettre(new MessageDInvitation("rita.tremblay@exemple.invalid", LangueDeLInvitation.FRANCAIS,
                        PartDeLInvitation.LIEN, LIEN, Optional.empty()))).isInstanceOf(RemiseNonAboutie.class);
    }

    private static URI adresse(String chemin) {
        return URI.create("http://" + MAILPIT.getHost() + ":" + MAILPIT.getMappedPort(8025) + chemin);
    }

    private static JsonNode lire(String chemin) throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpResponse<String> reponse = client.send(HttpRequest.newBuilder(adresse(chemin)).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            assertThat(reponse.statusCode()).isEqualTo(200);
            return JSON.readTree(reponse.body());
        }
    }
}
