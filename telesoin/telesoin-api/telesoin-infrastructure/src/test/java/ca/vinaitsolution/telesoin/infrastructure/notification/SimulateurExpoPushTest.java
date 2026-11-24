package ca.vinaitsolution.telesoin.infrastructure.notification;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Le simulateur lui-même, contre le contrat public d'Expo Push : sans cette preuve, un simulateur complaisant ferait
 * passer pour conforme un client qui ne l'est pas.
 */
@DisplayName("Simulateur de la passerelle Expo Push (bac à sable, ADR-0095)")
class SimulateurExpoPushTest {

    private final SimulateurExpoPush simulateur = new SimulateurExpoPush();
    private final HttpClient client = HttpClient.newHttpClient();

    @AfterEach
    void arreter() {
        simulateur.close();
    }

    private HttpResponse<String> envoyer(String methode, String type, String corps) throws IOException,
            InterruptedException {
        HttpRequest.Builder requete = HttpRequest.newBuilder(simulateur.adresse().resolve(SimulateurExpoPush.CHEMIN))
                .method(methode, HttpRequest.BodyPublishers.ofString(corps));
        if (type != null) {
            requete.header("Content-Type", type);
        }
        return client.send(requete.build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test
    @DisplayName("un ticket par message, dans l'ordre : ok, DeviceNotRegistered, MessageRateExceeded")
    void tickets() throws Exception {
        HttpResponse<String> reponse = envoyer("POST", "application/json", "[{\"to\":\"ExpoPushToken[a]\"},"
                + "{\"to\":\"ExpoPushToken[Perime]\"},{\"to\":\"ExponentPushToken[Sature]\"}]");

        assertThat(reponse.statusCode()).isEqualTo(200);
        assertThat(reponse.body()).startsWith("{\"data\":[{\"status\":\"ok\",\"id\":")
                .contains("\"details\":{\"error\":\"DeviceNotRegistered\"}",
                        "\"details\":{\"error\":\"MessageRateExceeded\"}");
        assertThat(simulateur.requetes()).singleElement().satisfies(requete -> assertThat(requete.corps()).hasSize(3));
    }

    @Test
    @DisplayName("une requête mal formée reçoit 400 et la liste de ses erreurs")
    void validation() throws Exception {
        assertThat(envoyer("POST", "text/plain", "[]").statusCode()).isEqualTo(400);
        assertThat(envoyer("POST", null, "[]").statusCode()).isEqualTo(400);
        assertThat(envoyer("POST", "application/json", "pas du json").statusCode()).isEqualTo(400);
        assertThat(envoyer("POST", "application/json", "[]").statusCode()).isEqualTo(400);
        assertThat(envoyer("POST", "application/json", "{\"to\":\"ExpoPushToken[a]\"}").statusCode()).isEqualTo(400);
        assertThat(envoyer("POST", "application/json", "[{\"to\":\"x\".repeat(1)}]").statusCode()).isEqualTo(400);
        assertThat(envoyer("POST", "application/json", "[" + "{\"to\":\"ExpoPushToken[a]\"},".repeat(100)
                + "{\"to\":\"ExpoPushToken[a]\"}]").statusCode()).isEqualTo(400);
        HttpResponse<String> mauvaisJeton = envoyer("POST", "application/json", "[{\"to\":\"abc\"}]");
        assertThat(mauvaisJeton.body()).contains("\"errors\":[{\"code\":\"VALIDATION_ERROR\"");
        assertThat(envoyer("GET", null, "").statusCode()).isEqualTo(405);
    }

    @Test
    @DisplayName("statut imposé, réponse tronquée et illisible ne valent que pour la requête suivante")
    void reglages() throws Exception {
        String un = "[{\"to\":\"ExpoPushToken[a]\"}]";
        simulateur.imposerLeStatut(429);
        assertThat(envoyer("POST", "application/json", un).statusCode()).isEqualTo(429);
        simulateur.tronquerLaReponse();
        assertThat(envoyer("POST", "application/json", un).body()).isEqualTo("{\"data\":[]}");
        simulateur.rendreLaReponseIllisible();
        assertThat(envoyer("POST", "application/json", un).body()).startsWith("<html>");
        assertThat(envoyer("POST", "application/json", un).body()).contains("\"status\":\"ok\"");
    }
}
