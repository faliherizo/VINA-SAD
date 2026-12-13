package ca.vinaitsolution.telesoin.presence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.communication.RegistreDePresence;
import ca.vinaitsolution.telesoin.infrastructure.securite.HorlogeReglable;
import ca.vinaitsolution.telesoin.infrastructure.persistance.PresencesTempsReelRepository;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.RegistreDePresenceEnBase;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

/**
 * Présence partagée en base (Devis 17.5; ADR-0191, ADR-0224), jouée sur chaque SGBD réel : le contrat du registre, puis
 * ce qui n'appartient qu'au partage — deux instances sur la même table, la validité qui écarte une instance arrêtée
 * sans prévenir, le renouvellement, les ouvertures simultanées d'une même connexion.
 *
 * <p>Les instants viennent de l'horloge injectée : une {@link HorlogeReglable} commune aux instances d'un essai fait
 * passer la validité sans attendre.
 */
interface ContratDuRegistreDePresencePartage extends ContratDuRegistreDePresence {

    Duration VALIDITE = Duration.ofSeconds(60);

    JdbcTemplate jdbc();

    PresencesTempsReelRepository presences();

    /** Le registre du contrat commun, tenu par la classe d'essai (une interface ne garde pas d'état). */
    RegistreDePresenceEnBase registrePartage();

    @Override
    default RegistreDePresence registre() {
        return registrePartage();
    }

    @Override
    default void surConnexion(SessionConnectedEvent evenement) {
        registrePartage().surConnexion(evenement);
    }

    @Override
    default void surDeconnexion(SessionDisconnectEvent evenement) {
        registrePartage().surDeconnexion(evenement);
    }

    default RegistreDePresenceEnBase instance(Clock horloge) {
        return new RegistreDePresenceEnBase(presences(), horloge,
                new RegistreDePresenceEnBase.Reglage(UUID.randomUUID().toString(), VALIDITE));
    }

    private static HorlogeReglable horloge() {
        return new HorlogeReglable(Instant.now().truncatedTo(ChronoUnit.MICROS));
    }

    private static void connecter(RegistreDePresenceEnBase registre, String session, String qui) {
        registre.surConnexion(new SessionConnectedEvent(registre,
                ContratDuRegistreDePresence.trame(StompCommand.CONNECTED, session, qui)));
    }

    private int lignesDe(String qui) {
        return jdbc().queryForObject("select count(*) from presence_temps_reel where utilisateur = ?", Integer.class,
                qui);
    }

    @Test
    @DisplayName("partage : connectée à l'instance B, une personne est joignable vue de l'instance A")
    default void deuxInstances() {
        HorlogeReglable horloge = horloge();
        RegistreDePresenceEnBase a = instance(horloge);
        RegistreDePresenceEnBase b = instance(horloge);
        String qui = personne();
        connecter(b, "session-b", qui);
        assertThat(a.estEnLigne(qui)).isTrue();
        assertThat(a.enLigne()).contains(qui);
        // Même identifiant de session STOMP chez A : une autre connexion, qui ne ferme pas celle de B.
        connecter(a, "session-b", qui);
        a.surDeconnexion(new SessionDisconnectEvent(a,
                ContratDuRegistreDePresence.trame(StompCommand.DISCONNECT, "session-b", qui), "session-b",
                CloseStatus.NORMAL));
        assertThat(b.estEnLigne(qui)).isTrue();
    }

    @Test
    @DisplayName("partage : une instance arrêtée sans prévenir ne laisse personne en ligne au-delà de la validité, puis s'efface")
    default void instanceArretee() {
        HorlogeReglable horloge = horloge();
        RegistreDePresenceEnBase arretee = instance(horloge);
        RegistreDePresenceEnBase vivante = instance(horloge);
        String qui = personne();
        connecter(arretee, "s-1", qui);
        horloge.avancer(VALIDITE.minusSeconds(1));
        assertThat(vivante.estEnLigne(qui)).as("encore dans sa validité").isTrue();

        horloge.avancer(Duration.ofSeconds(1));
        assertThat(vivante.estEnLigne(qui)).as("la validité est exclue").isFalse();
        assertThat(vivante.enLigne()).doesNotContain(qui);
        vivante.renouveler();
        assertThat(lignesDe(qui)).isZero();
    }

    @Test
    @DisplayName("partage : renouvelée à temps, la connexion d'une instance en service reste comptée")
    default void renouvellement() {
        HorlogeReglable horloge = horloge();
        RegistreDePresenceEnBase enService = instance(horloge);
        String qui = personne();
        connecter(enService, "s-1", qui);
        horloge.avancer(VALIDITE.minusSeconds(10));
        enService.renouveler();
        horloge.avancer(VALIDITE.minusSeconds(10));
        assertThat(enService.estEnLigne(qui)).isTrue();
        assertThat(lignesDe(qui)).isEqualTo(1);
    }

    @Test
    @DisplayName("partage : une connexion rouverte est renouvelée, et peut changer de titulaire")
    default void reouverture() {
        HorlogeReglable horloge = horloge();
        RegistreDePresenceEnBase instance = instance(horloge);
        String avant = personne();
        String apres = personne();
        connecter(instance, "s-1", avant);
        horloge.avancer(VALIDITE.minusSeconds(1));
        connecter(instance, "s-1", apres);
        horloge.avancer(Duration.ofSeconds(30));

        assertThat(instance.estEnLigne(apres)).as("rouverte, la connexion repart pour une validité").isTrue();
        assertThat(instance.estEnLigne(avant)).isFalse();
        assertThat(lignesDe(avant)).isZero();
    }

    @Test
    @DisplayName("partage : à l'arrêt ordonné, les connexions de l'instance s'effacent aussitôt; celles des autres restent")
    default void arretOrdonne() {
        HorlogeReglable horloge = horloge();
        RegistreDePresenceEnBase partante = instance(horloge);
        RegistreDePresenceEnBase restante = instance(horloge);
        String une = personne();
        String autre = personne();
        connecter(partante, "s-1", une);
        connecter(restante, "s-2", autre);
        partante.oublierCetteInstance();
        assertThat(restante.estEnLigne(une)).isFalse();
        assertThat(restante.estEnLigne(autre)).isTrue();
    }

    @Test
    @DisplayName("partage : huit ouvertures simultanées de la même connexion n'en font qu'une, vingt fois de suite")
    default void ouverturesConcurrentes() throws Exception {
        RegistreDePresenceEnBase instance = instance(horloge());
        String qui = personne();
        ExecutorService fils = Executors.newFixedThreadPool(8);
        try {
            for (int tour = 0; tour < 20; tour++) {
                String session = "meme-session-" + tour;
                CountDownLatch depart = new CountDownLatch(1);
                List<Future<?>> ouvertures = new ArrayList<>();
                for (int rang = 0; rang < 8; rang++) {
                    ouvertures.add(fils.submit(() -> {
                        depart.await();
                        connecter(instance, session, qui);
                        return null;
                    }));
                }
                depart.countDown();
                for (Future<?> ouverture : ouvertures) {
                    ouverture.get(60, TimeUnit.SECONDS);
                }
            }
        } finally {
            fils.shutdownNow();
        }
        assertThat(lignesDe(qui)).as("une ligne par connexion, aucune collision sur la clé").isEqualTo(20);
        assertThat(instance.estEnLigne(qui)).isTrue();
    }

    @Test
    @DisplayName("partage : refuse un identifiant d'instance vide et une validité de moins d'une seconde")
    default void reglagesRefuses() {
        assertThatThrownBy(() -> new RegistreDePresenceEnBase.Reglage(" ", VALIDITE))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RegistreDePresenceEnBase.Reglage(null, VALIDITE))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RegistreDePresenceEnBase.Reglage("a", Duration.ofMillis(500)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RegistreDePresenceEnBase.Reglage("a", null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(registrePartage().estEnLigne(null)).isFalse();
    }
}
