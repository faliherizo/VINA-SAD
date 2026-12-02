package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

/**
 * Origines admises à ouvrir la voie montante.
 *
 * <p>Ce test existe à cause d'un défaut qui s'est présenté comme un problème de réseau. Derrière le
 * relais, le serveur ne voyait que son nom d'hôte interne — sans le port public — tandis que le
 * navigateur annonçait l'adresse qu'il avait réellement demandée. La vérification implicite « même
 * origine » comparait donc deux adresses qui ne coïncident jamais, et refusait chaque connexion.
 * L'interface, elle, annonçait à l'usager que <em>son</em> réseau bloquait peut-être la liaison.
 *
 * <p>Un tel défaut ne se voit qu'en ouvrant une vraie poignée de main avec un en-tête d'origine.
 * Les deux cas comptent autant l'un que l'autre : l'origine déclarée doit passer, et toute autre
 * doit être refusée — une correction qui ouvrirait la voie à n'importe quelle origine « réglerait »
 * le symptôme en supprimant la protection.
 */
@EssaiDIntegration
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "telesoin.tempsreel.origines=http://origine-declaree.test",
                "spring.datasource.url="
                        + "jdbc:h2:mem:telesoin-origines;DB_CLOSE_DELAY=-1;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                        + "DEFAULT_NULL_ORDERING=HIGH"})
@ActiveProfiles("dev")
@DisplayName("Origine de la poignée de main temps réel")
class OrigineDeLaPoigneeDeMainTest {

    @LocalServerPort
    private int port;

    private StompSession ouvrirDepuis(String origine) throws Exception {
        WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());
        client.setMessageConverter(new MappingJackson2MessageConverter());

        WebSocketHttpHeaders poigneeDeMain = new WebSocketHttpHeaders();
        if (origine != null) {
            poigneeDeMain.setOrigin(origine);
        }

        // L'identité voyage sur la poignée de main, seule lue (ADR-0022).
        poigneeDeMain.add("X-Telesoin-Utilisateur", "inf.tremblay");
        poigneeDeMain.add("X-Telesoin-Etablissement", "SQ-CN");
        poigneeDeMain.add("X-Telesoin-Roles", "ROLE_TS_INTERVENANT");

        return client.connectAsync("ws://localhost:%d/ws/telesoin".formatted(port),
                        poigneeDeMain, new StompHeaders(), new StompSessionHandlerAdapter() { })
                .get(10, TimeUnit.SECONDS);
    }

    @Test
    @Timeout(30)
    @DisplayName("accepte l'origine déclarée")
    void origineDeclaree() throws Exception {
        StompSession session = ouvrirDepuis("http://origine-declaree.test");

        assertThat(session.isConnected())
                .as("l'adresse publique de l'application doit pouvoir ouvrir la voie montante")
                .isTrue();

        session.disconnect();
    }

    @Test
    @Timeout(30)
    @DisplayName("refuse toute autre origine")
    void origineTierce() {
        assertThatThrownBy(() -> ouvrirDepuis("http://site-tiers.example"))
                .as("une page tierce ne doit pas pouvoir ouvrir une voie vers le dossier")
                .isNotNull();
    }

    @Test
    @Timeout(30)
    @DisplayName("accepte un client sans origine — un navigateur en pose toujours une")
    void sansOrigine() throws Exception {
        // Les clients non navigateurs — application mobile, sonde de supervision — n'envoient pas
        // d'en-tête d'origine. Les refuser n'apporterait aucune sécurité : l'en-tête n'est
        // contraignant que dans un navigateur, et c'est la session qui autorise, pas l'origine.
        StompSession session = ouvrirDepuis(null);

        assertThat(session.isConnected()).isTrue();

        session.disconnect();
    }
}
