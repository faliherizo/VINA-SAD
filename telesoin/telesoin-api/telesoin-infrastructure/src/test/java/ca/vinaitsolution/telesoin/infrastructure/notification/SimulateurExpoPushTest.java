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

    private HttpResponse<String> recus(String corps) throws IOException, InterruptedException {
        return client.send(HttpRequest.newBuilder(simulateur.adresse().resolve(SimulateurExpoPush.CHEMIN_DES_RECUS))
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(corps)).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    @Test
    @DisplayName("ADR-0109 : chaque ticket est unique, et son reçu dit remis, appareil inconnu ou identifiants refusés")
    void recusParTicket() throws Exception {
        String corps = envoyer("POST", "application/json", "[{\"to\":\"ExpoPushToken[a]\"},"
                + "{\"to\":\"ExpoPushToken[Desinstalle]\"},{\"to\":\"ExpoPushToken[Identifiants]\"}]").body();
        tools.jackson.databind.JsonNode data = tools.jackson.databind.json.JsonMapper.builderWithJackson2Defaults().build().readTree(corps)
                .path("data");
        String ok = data.get(0).get("id").asString();
        String desinstalle = data.get(1).get("id").asString();
        String identifiants = data.get(2).get("id").asString();
        assertThat(java.util.Set.of(ok, desinstalle, identifiants)).hasSize(3);

        simulateur.retenirLesRecus(true);
        assertThat(recus("{\"ids\":[\"" + ok + "\"]}").body()).as("pas encore prêts").isEqualTo("{\"data\":{}}");
        simulateur.retenirLesRecus(false);
        HttpResponse<String> reponse = recus("{\"ids\":[\"" + ok + "\",\"" + desinstalle + "\",\"" + identifiants
                + "\",\"inconnu\"]}");

        assertThat(reponse.statusCode()).isEqualTo(200);
        tools.jackson.databind.JsonNode releves = tools.jackson.databind.json.JsonMapper.builderWithJackson2Defaults().build()
                .readTree(reponse.body()).path("data");
        assertThat(releves.path(ok).path("status").asString()).isEqualTo("ok");
        assertThat(releves.path(desinstalle).path("details").path("error").asString()).isEqualTo("DeviceNotRegistered");
        assertThat(releves.path(identifiants).path("details").path("error").asString()).isEqualTo("InvalidCredentials");
        assertThat(releves.has("inconnu")).as("un ticket inconnu est absent").isFalse();
        assertThat(simulateur.demandesDeRecus()).hasSize(2);
    }

    @Test
    @DisplayName("ADR-0109 : une demande de reçus mal formée reçoit 400; le statut imposé vaut aussi pour elle")
    void validationDesRecus() throws Exception {
        assertThat(recus("{}").statusCode()).isEqualTo(400);
        assertThat(recus("{\"ids\":[]}").statusCode()).isEqualTo(400);
        assertThat(recus("{\"ids\":[" + "\"a\",".repeat(1000) + "\"a\"]}").statusCode()).isEqualTo(400);
        simulateur.imposerLeStatut(503);
        assertThat(recus("{\"ids\":[\"a\"]}").statusCode()).isEqualTo(503);
        assertThat(client.send(HttpRequest.newBuilder(simulateur.adresse().resolve(SimulateurExpoPush
                .CHEMIN_DES_RECUS)).GET().build(), HttpResponse.BodyHandlers.ofString()).statusCode()).isEqualTo(405);
    }
}
