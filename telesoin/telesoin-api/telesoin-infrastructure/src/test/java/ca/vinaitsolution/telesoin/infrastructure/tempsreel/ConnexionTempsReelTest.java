package ca.vinaitsolution.telesoin.infrastructure.tempsreel;

import static org.assertj.core.api.Assertions.assertThat;

import java.security.Principal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;

@DisplayName("Connexion temps réel lue d'une trame STOMP (ADR-0191)")
class ConnexionTempsReelTest {

    @Test
    @DisplayName("une trame portant session et personne donne la connexion entière")
    void connexionEntiere() {
        assertThat(ConnexionTempsReel.de(trame("s-1", "ana@vina.ca")))
                .contains(new ConnexionTempsReel("s-1", "ana@vina.ca"));
    }

    @Test
    @DisplayName("sans session, ou une session vide, aucune connexion n'est retenue")
    void sansSession() {
        assertThat(ConnexionTempsReel.de(trame(null, "ana@vina.ca"))).isEmpty();
        assertThat(ConnexionTempsReel.de(trame(" ", "ana@vina.ca"))).isEmpty();
    }

    @Test
    @DisplayName("une personne au nom vide n'est personne : ni utilisateur, ni connexion")
    void nomVide() {
        assertThat(ConnexionTempsReel.utilisateurDe(trame("s-1", " "))).isEmpty();
        assertThat(ConnexionTempsReel.de(trame("s-1", " "))).isEmpty();
    }

    @Test
    @DisplayName("sans principal, la trame ne nomme personne")
    void sansPrincipal() {
        assertThat(ConnexionTempsReel.utilisateurDe(trame("s-1", null))).isEmpty();
    }

    private static Message<byte[]> trame(String session, String utilisateur) {
        StompHeaderAccessor entetes = StompHeaderAccessor.create(StompCommand.CONNECT);
        entetes.setSessionId(session);
        if (utilisateur != null) {
            Principal principal = () -> utilisateur;
            entetes.setUser(principal);
        }
        return MessageBuilder.createMessage(new byte[0], entetes.getMessageHeaders());
    }
}
