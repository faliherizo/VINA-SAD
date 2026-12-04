package ca.vinaitsolution.telesoin.presence;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.communication.RegistreDePresence;
import java.security.Principal;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

/**
 * Contrat du port {@link RegistreDePresence}, exécuté contre chaque implémentation (ADR-0191) : une seule règle
 * observable, qu'elle soit tenue en mémoire ou partagée en base.
 */
interface ContratDuRegistreDePresence {

    RegistreDePresence registre();

    void surConnexion(SessionConnectedEvent evenement);

    void surDeconnexion(SessionDisconnectEvent evenement);

    /** Une personne inconnue des autres essais : la base est partagée par toute la passe. */
    default String personne() {
        return "presence." + UUID.randomUUID();
    }

    default String ouvrir(String utilisateur) {
        String session = UUID.randomUUID().toString();
        surConnexion(new SessionConnectedEvent(this, trame(StompCommand.CONNECTED, session, utilisateur)));
        return session;
    }

    default void fermer(String session, String utilisateur) {
        surDeconnexion(new SessionDisconnectEvent(this, trame(StompCommand.DISCONNECT, session, utilisateur), session,
                CloseStatus.NORMAL));
    }

    static Message<byte[]> trame(StompCommand commande, String session, String utilisateur) {
        StompHeaderAccessor entetes = StompHeaderAccessor.create(commande);
        entetes.setSessionId(session);
        if (utilisateur != null) {
            Principal principal = () -> utilisateur;
            entetes.setUser(principal);
        }
        return MessageBuilder.createMessage(new byte[0], entetes.getMessageHeaders());
    }

    @Test
    @DisplayName("une connexion rend joignable; sa déconnexion ne l'est plus")
    default void connexionPuisDeconnexion() {
        String qui = personne();
        assertThat(registre().estEnLigne(qui)).isFalse();
        String session = ouvrir(qui);
        assertThat(registre().estEnLigne(qui)).isTrue();
        assertThat(registre().enLigne()).contains(qui);
        fermer(session, qui);
        assertThat(registre().estEnLigne(qui)).isFalse();
        assertThat(registre().enLigne()).doesNotContain(qui);
    }

    @Test
    @DisplayName("fermer un onglet sur deux ne rend pas absent")
    default void deuxOnglets() {
        String qui = personne();
        String premier = ouvrir(qui);
        String second = ouvrir(qui);
        fermer(premier, qui);
        assertThat(registre().estEnLigne(qui)).isTrue();
        fermer(second, qui);
        assertThat(registre().estEnLigne(qui)).isFalse();
    }

    @Test
    @DisplayName("deux personnes connectées figurent toutes deux, chacune une fois")
    default void deuxPersonnes() {
        String une = personne();
        String autre = personne();
        ouvrir(une);
        ouvrir(une);
        ouvrir(autre);
        assertThat(registre().enLigne()).contains(une, autre);
        assertThat(registre().enLigne().stream().filter(une::equals).count()).isEqualTo(1);
    }

    @Test
    @DisplayName("une trame sans identité ne rend personne joignable; une identité absente n'est pas en ligne")
    default void sansIdentite() {
        int avant = registre().enLigne().size();
        surConnexion(new SessionConnectedEvent(this, trame(StompCommand.CONNECTED, "sans-identite", null)));
        assertThat(registre().enLigne()).hasSize(avant);
        assertThat(registre().estEnLigne(null)).isFalse();
    }
}
