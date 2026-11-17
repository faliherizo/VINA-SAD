package ca.vinaitsolution.telesoin.infrastructure.tempsreel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;

/**
 * Canal temps réel : diffusion, identité de session, jeton du serveur média.
 *
 * <p>Ce qui est protégé : une notification part sur la file de <strong>son</strong> usager; une
 * session sans identité est refusée; un rôle inconnu n'accorde rien; un secret trop court ne
 * signe aucun jeton.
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

    @Nested
    @DisplayName("Identité d'une session STOMP")
    class Identite {

        private final IdentiteDeLaSessionStomp intercepteur = new IdentiteDeLaSessionStomp();

        private Message<byte[]> connect(String utilisateur, String etablissement) {
            StompHeaderAccessor entetes = StompHeaderAccessor.create(StompCommand.CONNECT);
            if (utilisateur != null) {
                entetes.addNativeHeader("X-Telesoin-Utilisateur", utilisateur);
            }
            if (etablissement != null) {
                entetes.addNativeHeader("X-Telesoin-Etablissement", etablissement);
            }
            entetes.addNativeHeader("X-Telesoin-Roles", "ROLE_TS_INTERVENANT, ROLE_INCONNU");
            entetes.setSessionAttributes(new HashMap<>());
            // Comme dans le courtier : l'intercepteur complète les en-têtes de la trame reçue.
            entetes.setLeaveMutable(true);
            return MessageBuilder.createMessage(new byte[0], entetes.getMessageHeaders());
        }

        @Test
        @DisplayName("une connexion sans établissement est refusée")
        void connexionSansIdentite() {
            Message<byte[]> sansEtablissement = connect("inf.tremblay", null);

            assertThatThrownBy(() -> intercepteur.preSend(sansEtablissement, new CanalEspion()))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("sans identité");
        }

        @Test
        @DisplayName("une session connectée se relit en contexte; un rôle inconnu n'accorde rien")
        void contexteReconstitue() {
            Message<byte[]> message = connect("inf.tremblay", "SQ-CN");
            intercepteur.preSend(message, new CanalEspion());
            Map<String, Object> attributs = StompHeaderAccessor.wrap(message).getSessionAttributes();

            ContexteAutorisation contexte = IdentiteDeLaSessionStomp.contexteDe(attributs);

            assertThat(contexte.etablissement().code()).isEqualTo("SQ-CN");
            assertThat(IdentiteDeLaSessionStomp.rolesDepuis("ROLE_TS_INTERVENANT, ROLE_INCONNU"))
                    .containsExactly(Role.ROLE_TS_INTERVENANT);
        }

        @Test
        @DisplayName("une session sans attributs a perdu son identité : refus")
        void sansAttributs() {
            assertThatThrownBy(() -> IdentiteDeLaSessionStomp.contexteDe(null))
                    .isInstanceOf(IllegalStateException.class);
        }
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
