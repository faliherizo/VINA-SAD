package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.communication.RegistreDePresence;
import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import java.util.concurrent.TimeUnit;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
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
 * Présence : qui est joignable, et à partir de quand.
 *
 * <p>Éprouvée sur de <strong>vraies connexions</strong>, seule façon de vérifier ce qui est en jeu :
 * la présence est déduite des événements de session du serveur, et non d'un état que l'application
 * tiendrait à jour elle-même. Un test qui appellerait directement le registre ne dirait rien de ce
 * branchement — et c'est précisément lui qui casse en silence.
 *
 * <p>Le cas des deux onglets est vérifié explicitement : c'est le comportement ordinaire d'une
 * intervenante qui ouvre deux dossiers, et une implémentation par simple drapeau la déclarerait
 * absente dès qu'elle referme le premier.
 */
@EssaiDIntegration
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url="
                + "jdbc:h2:mem:telesoin-presence;DB_CLOSE_DELAY=-1;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                + "DEFAULT_NULL_ORDERING=HIGH")
@ActiveProfiles("dev")
@DisplayName("Présence temps réel")
class PresenceTempsReelTest {

    @LocalServerPort
    private int port;

    @Autowired
    private RegistreDePresence presences;

    private StompSession connecter(String utilisateur) throws Exception {
        WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());
        client.setMessageConverter(new MappingJackson2MessageConverter());

        // L'identité voyage sur la poignée de main, seule lue (ADR-0022).
        WebSocketHttpHeaders identite = new WebSocketHttpHeaders();
        identite.add("X-Telesoin-Utilisateur", utilisateur);
        identite.add("X-Telesoin-Etablissement", "SQ-CN");
        identite.add("X-Telesoin-Roles", "ROLE_TS_INTERVENANT");

        return client.connectAsync("ws://localhost:%d/ws/telesoin".formatted(port),
                        identite, new StompHeaders(), new StompSessionHandlerAdapter() { })
                .get(10, TimeUnit.SECONDS);
    }

    @Test
    @Timeout(30)
    @DisplayName("une connexion rend joignable, une déconnexion ne l'est plus")
    void cycleDeVie() throws Exception {
        String utilisateur = "inf.presence";
        assertThat(presences.estEnLigne(utilisateur)).isFalse();

        StompSession session = connecter(utilisateur);

        Awaitility.await().atMost(10, TimeUnit.SECONDS)
                .until(() -> presences.estEnLigne(utilisateur));
        assertThat(presences.enLigne()).contains(utilisateur);

        session.disconnect();

        // Une personne qui ferme son écran doit cesser d'apparaître disponible : l'appeler
        // ferait sonner dans le vide, et c'est ce qui décourage d'essayer une seconde fois.
        Awaitility.await().atMost(10, TimeUnit.SECONDS)
                .until(() -> !presences.estEnLigne(utilisateur));
    }

    @Test
    @Timeout(30)
    @DisplayName("fermer un onglet sur deux ne rend pas absent")
    void deuxOnglets() throws Exception {
        String utilisateur = "inf.deux.onglets";

        StompSession premier = connecter(utilisateur);
        StompSession second = connecter(utilisateur);
        Awaitility.await().atMost(10, TimeUnit.SECONDS)
                .until(() -> presences.estEnLigne(utilisateur));

        premier.disconnect();

        // Le second onglet est toujours ouvert : la personne est devant son écran. Un drapeau
        // plutôt qu'un compte l'aurait déclarée absente ici.
        Thread.sleep(500);
        assertThat(presences.estEnLigne(utilisateur))
                .as("une intervenante qui ouvre deux dossiers reste joignable")
                .isTrue();

        second.disconnect();
        Awaitility.await().atMost(10, TimeUnit.SECONDS)
                .until(() -> !presences.estEnLigne(utilisateur));
    }

    @Test
    @Timeout(30)
    @DisplayName("deux personnes connectées figurent toutes deux")
    void plusieursPersonnes() throws Exception {
        StompSession une = connecter("inf.une");
        StompSession deux = connecter("inf.deux");

        Awaitility.await().atMost(10, TimeUnit.SECONDS)
                .until(() -> presences.enLigne().containsAll(java.util.Set.of("inf.une", "inf.deux")));

        une.disconnect();
        deux.disconnect();
    }
}
