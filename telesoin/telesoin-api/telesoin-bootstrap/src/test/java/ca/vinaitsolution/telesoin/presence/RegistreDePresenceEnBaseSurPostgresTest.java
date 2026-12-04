package ca.vinaitsolution.telesoin.presence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.communication.RegistreDePresence;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.RegistreDePresenceEnBase;
import ca.vinaitsolution.telesoin.persistance.SurPostgresReel;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

/**
 * Présence partagée en base (Devis 17.5, ADR-0191) : le contrat du registre, puis ce qui n'appartient qu'au partage —
 * deux instances sur la même table, la validité qui écarte une instance arrêtée sans prévenir, le renouvellement.
 */
@DisplayName("Présence partagée entre instances, sur PostgreSQL (ADR-0191)")
class RegistreDePresenceEnBaseSurPostgresTest extends SurPostgresReel implements ContratDuRegistreDePresence {

    @Autowired private JdbcTemplate jdbc;

    private RegistreDePresenceEnBase instance;

    private RegistreDePresenceEnBase instance(Duration validite) {
        return new RegistreDePresenceEnBase(jdbc, UUID.randomUUID().toString(), validite);
    }

    @Override
    public RegistreDePresence registre() {
        if (instance == null) {
            instance = instance(Duration.ofSeconds(60));
        }
        return instance;
    }

    @Override
    public void surConnexion(SessionConnectedEvent evenement) {
        ((RegistreDePresenceEnBase) registre()).surConnexion(evenement);
    }

    @Override
    public void surDeconnexion(SessionDisconnectEvent evenement) {
        ((RegistreDePresenceEnBase) registre()).surDeconnexion(evenement);
    }

    private static void connecter(RegistreDePresenceEnBase registre, String session, String qui) {
        registre.surConnexion(new SessionConnectedEvent(registre,
                ContratDuRegistreDePresence.trame(StompCommand.CONNECTED, session, qui)));
    }

    @Test
    @DisplayName("connectée à l'instance B, une personne est joignable vue de l'instance A")
    void deuxInstances() {
        RegistreDePresenceEnBase a = instance(Duration.ofSeconds(60));
        RegistreDePresenceEnBase b = instance(Duration.ofSeconds(60));
        String qui = personne();
        connecter(b, "session-b", qui);
        assertThat(a.estEnLigne(qui)).isTrue();
        assertThat(a.enLigne()).contains(qui);
        // Même identifiant de session STOMP chez A : une autre connexion, qui ne ferme pas celle de B.
        connecter(a, "session-b", qui);
        a.surDeconnexion(new SessionDisconnectEvent(a,
                ContratDuRegistreDePresence.trame(StompCommand.DISCONNECT, "session-b", qui), "session-b",
                org.springframework.web.socket.CloseStatus.NORMAL));
        assertThat(b.estEnLigne(qui)).isTrue();
    }

    @Test
    @DisplayName("une instance arrêtée sans prévenir ne laisse personne en ligne au-delà de la validité, puis s'efface")
    void instanceArretee() throws Exception {
        RegistreDePresenceEnBase arretee = instance(Duration.ofSeconds(1));
        RegistreDePresenceEnBase vivante = instance(Duration.ofSeconds(1));
        String qui = personne();
        connecter(arretee, "s-1", qui);
        assertThat(vivante.estEnLigne(qui)).isTrue();

        Thread.sleep(1_300);
        assertThat(vivante.estEnLigne(qui)).isFalse();
        assertThat(vivante.enLigne()).doesNotContain(qui);
        vivante.renouveler();
        assertThat(jdbc.queryForObject("select count(*) from presence_temps_reel where utilisateur = ?",
                Integer.class, qui)).isZero();
    }

    @Test
    @DisplayName("renouvelée à temps, la connexion d'une instance en service reste comptée")
    void renouvellement() throws Exception {
        RegistreDePresenceEnBase enService = instance(Duration.ofSeconds(2));
        String qui = personne();
        connecter(enService, "s-1", qui);
        Thread.sleep(1_200);
        enService.renouveler();
        Thread.sleep(1_200);
        assertThat(enService.estEnLigne(qui)).isTrue();
    }

    @Test
    @DisplayName("à l'arrêt ordonné, les connexions de l'instance s'effacent aussitôt; celles des autres restent")
    void arretOrdonne() {
        RegistreDePresenceEnBase partante = instance(Duration.ofSeconds(60));
        RegistreDePresenceEnBase restante = instance(Duration.ofSeconds(60));
        String une = personne();
        String autre = personne();
        connecter(partante, "s-1", une);
        connecter(restante, "s-2", autre);
        partante.oublierCetteInstance();
        assertThat(restante.estEnLigne(une)).isFalse();
        assertThat(restante.estEnLigne(autre)).isTrue();
    }

    @Test
    @DisplayName("refuse un identifiant d'instance vide et une validité de moins d'une seconde")
    void parametresRefuses() {
        assertThatThrownBy(() -> new RegistreDePresenceEnBase(jdbc, " ", Duration.ofSeconds(60)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RegistreDePresenceEnBase(jdbc, null, Duration.ofSeconds(60)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RegistreDePresenceEnBase(jdbc, "a", Duration.ofMillis(500)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RegistreDePresenceEnBase(jdbc, "a", null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
