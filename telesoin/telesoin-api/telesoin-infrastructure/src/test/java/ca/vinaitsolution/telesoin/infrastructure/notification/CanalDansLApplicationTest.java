package ca.vinaitsolution.telesoin.infrastructure.notification;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.notification.Canal;
import ca.vinaitsolution.telesoin.domain.notification.CanalDeNotification;
import ca.vinaitsolution.telesoin.domain.notification.SujetDeNotification;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessagingTemplate;

/** Le canal dans l'application, sur la voie STOMP (ADR-0095) : contrat du port, et file individuelle visée. */
@DisplayName("Canal dans l'application (ADR-0095)")
class CanalDansLApplicationTest extends ContratDuCanalDeNotification {

    private final List<Message<?>> recus = new ArrayList<>();

    private CanalDansLApplication sur(MessageChannel voie) {
        SimpMessagingTemplate messagerie = new SimpMessagingTemplate(voie);
        messagerie.setMessageConverter(new MappingJackson2MessageConverter());
        return new CanalDansLApplication(messagerie, etablissement -> Clock.fixed(Instant.EPOCH,
                ZoneId.of("America/Toronto")));
    }

    @Override
    protected boolean laisseDesRecus() {
        return false;
    }

    @Override
    protected CanalDeNotification canal() {
        return sur((message, delai) -> recus.add(message));
    }

    @Override
    protected CanalDeNotification canalEnPanne() {
        return sur((message, delai) -> {
            throw new MessageDeliveryException(message, "courtier saturé");
        });
    }

    @Override
    protected Canal canalAttendu() {
        return Canal.APPLICATION;
    }

    @Override
    protected List<String> transmis() {
        return recus.stream().map(message -> new String((byte[]) message.getPayload(), StandardCharsets.UTF_8))
                .toList();
    }

    @Test
    @DisplayName("la notification part sur la file individuelle du destinataire, à l'heure de l'établissement")
    void fileIndividuelle() {
        canal().livrer(notification(SujetDeNotification.TOURNEE_MODIFIEE, Canal.APPLICATION));

        assertThat(recus).singleElement().satisfies(message -> {
            assertThat(SimpMessageHeaderAccessor.getDestination(message.getHeaders()))
                    .isEqualTo("/user/" + DESTINATAIRE + "/queue/notifications");
            assertThat(new String((byte[]) message.getPayload(), StandardCharsets.UTF_8))
                    .contains("\"sujet\":\"TOURNEE_MODIFIEE\"", "\"lien\":\"/agenda\"", "\"le\":\"2026-11-24T09:00\"");
        });
    }
}
