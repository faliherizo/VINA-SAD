package ca.vinaitsolution.telesoin.infrastructure.tempsreel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessagingTemplate;

/**
 * Canal temps réel : diffusion, jeton du serveur média.
 *
 * <p>Ce qui est protégé : une notification part sur la file de <strong>son</strong> usager; un secret
 * trop court ne signe aucun jeton. L'identité et l'autorisation de la voie ont leurs propres essais
 * ({@link SecuriteDeLaVoieTempsReelTest}).
 */
@DisplayName("Temps réel")
class TempsReelTest {

    /** Canal qui retient ce qu'on lui envoie, sans réseau. */
    private static final class CanalEspion implements MessageChannel {
        final List<Message<?>> envoyes = new ArrayList<>();

        @Override
        public boolean send(Message<?> message, long delai) {
            envoyes.add(message);
            return true;
        }
    }

    @Test
    @DisplayName("une notification part sur la file individuelle de l'usager, titre et détail compris")
    void notificationSurLaFileDeLUsager() {
        CanalEspion canal = new CanalEspion();
        new DiffuseurTempsReel(new SimpMessagingTemplate(canal))
                .notifier("u-1", "Nouveau message", "Votre équipe vous a écrit.");

        Message<?> envoye = canal.envoyes.getFirst();
        assertThat(SimpMessageHeaderAccessor.getDestination(envoye.getHeaders()))
                .isEqualTo("/topic/usagers/u-1/notifications");
        assertThat(envoye.getPayload()).isEqualTo(
                Map.of("titre", "Nouveau message", "detail", "Votre équipe vous a écrit."));
    }

    @Test
    @DisplayName("un secret de moins de 32 octets ne signe aucun jeton")
    void secretTropCourt() {
        Clock horloge = Clock.systemUTC();

        assertThatThrownBy(() -> new EmetteurJetonLiveKit("cle", "trop-court", "ws://media", horloge))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("32");
    }
}
