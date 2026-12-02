package ca.vinaitsolution.telesoin.infrastructure.tempsreel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.domain.communication.AccesRelaisMedia;
import ca.vinaitsolution.telesoin.domain.communication.EmetteurJetonMedia;
import ca.vinaitsolution.telesoin.domain.communication.JetonAccesMedia;
import ca.vinaitsolution.telesoin.domain.communication.SessionAppel;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.nio.charset.StandardCharsets;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

/**
 * Relais TURN sur 443/TLS (Devis 23.5, 23.10, ADR-0048) : ce que le serveur annonce au poste, et
 * ce qu'il ne lui remet jamais.
 *
 * <p>Les identifiants sont recalculés ici comme le relais (coturn, {@code use-auth-secret}) les
 * recalcule : s'ils concordent, le relais les acceptera; le secret, lui, ne doit apparaître nulle
 * part dans ce que reçoit le client.
 */
@DisplayName("Relais TURN sur 443/TLS")
class RelaisTurnTest {

    private static final String SECRET = "un-secret-de-relais-turn-de-trente-deux-octets";
    private static final String RELAIS_443 = "turns:relais.exemple.quebec:443?transport=tcp";
    private static final Instant MAINTENANT = Instant.parse("2026-11-20T14:00:00Z");
    private static final Clock HORLOGE = Clock.fixed(MAINTENANT, ZoneOffset.UTC);

    private static RelaisTurn relais(String adresses) {
        return RelaisTurn.depuisConfiguration(adresses, SECRET, HORLOGE);
    }

    private static String hmacSha1(String message) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA1");
        mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA1"));
        return Base64.getEncoder().encodeToString(
                mac.doFinal(message.getBytes(StandardCharsets.UTF_8)));
    }

    @Nested
    @DisplayName("Configuration")
    class Configuration {

        @Test
        @DisplayName("sans adresse, aucun relais n'est déployé et aucun accès n'est remis")
        void sansAdresse() {
            for (String vide : new String[] {null, "", " , ,"}) {
                RelaisTurn relais = RelaisTurn.depuisConfiguration(vide, null, HORLOGE);

                assertThat(relais.estDeploye()).isFalse();
                assertThat(relais.accesPour("inf.tremblay")).isEmpty();
            }
            assertThat(RelaisTurn.aucun().estDeploye()).isFalse();
        }

        @Test
        @DisplayName("refuse de démarrer sans secret, ou avec un secret trop court")
        void secretExige() {
            assertThatThrownBy(() -> RelaisTurn.depuisConfiguration(RELAIS_443, null, HORLOGE))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("TELESOIN_RELAIS_SECRET");
            assertThatThrownBy(() -> RelaisTurn.depuisConfiguration(RELAIS_443, "court", HORLOGE))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("refuse un relais qui ne passe pas par TLS sur le port 443")
        void exigeTls443() {
            assertThatThrownBy(() -> relais("turn:relais.exemple.quebec:3478?transport=udp,"
                    + "turns:relais.exemple.quebec:5349?transport=tcp"))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("turns:<domaine>:443");
            assertThatThrownBy(() -> relais("https://relais.exemple.quebec"))
                    .as("une adresse qui n'est pas celle d'un relais")
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Accès remis à un participant")
    class Acces {

        @Test
        @DisplayName("annonce le relais sur 443/TLS, avec ses autres voies dans l'ordre configuré")
        void annonceLeRelais443() {
            RelaisTurn relais = relais(
                    " turn:relais.exemple.quebec:3478?transport=udp , " + RELAIS_443);

            List<AccesRelaisMedia> acces = relais.accesPour("inf.tremblay");

            assertThat(relais.estDeploye()).isTrue();
            assertThat(acces).singleElement().satisfies(a -> {
                assertThat(a.adresses()).containsExactly(
                        "turn:relais.exemple.quebec:3478?transport=udp", RELAIS_443);
                assertThat(a.traverseUnPareFeuLimiteAu443()).isTrue();
            });
        }

        @Test
        @DisplayName("des identifiants éphémères, propres au participant, que le relais recalcule")
        void identifiantsEphemeres() throws Exception {
            AccesRelaisMedia acces = relais(RELAIS_443).accesPour("inf.tremblay").get(0);

            Instant expiration = MAINTENANT.plus(RelaisTurn.DUREE_DE_VIE);
            assertThat(acces.expireA()).isEqualTo(expiration);
            assertThat(acces.utilisateur())
                    .isEqualTo(expiration.getEpochSecond() + ":inf.tremblay");
            assertThat(acces.motDePasse()).isEqualTo(hmacSha1(acces.utilisateur()));
        }

        @Test
        @DisplayName("ne remet jamais le secret du relais, ni à un participant ni à un autre")
        void secretJamaisRemis() {
            RelaisTurn relais = relais(RELAIS_443);
            AccesRelaisMedia intervenant = relais.accesPour("inf.tremblay").get(0);
            AccesRelaisMedia usager = relais.accesPour("usager-42").get(0);

            for (AccesRelaisMedia acces : List.of(intervenant, usager)) {
                assertThat(acces.motDePasse()).isNotEqualTo(SECRET).doesNotContain(SECRET);
                assertThat(acces.utilisateur()).doesNotContain(SECRET);
                assertThat(acces.toString()).doesNotContain(SECRET)
                        .doesNotContain(acces.motDePasse());
            }
            assertThat(intervenant.motDePasse())
                    .as("les identifiants d'un participant ne valent pas pour un autre")
                    .isNotEqualTo(usager.motDePasse());
        }

        @Test
        @DisplayName("un calcul impossible ne rend aucun accès, et l'échec garde sa cause")
        void calculImpossible() {
            RelaisTurn relais = relais(RELAIS_443);
            try (MockedStatic<Mac> mac = Mockito.mockStatic(Mac.class)) {
                mac.when(() -> Mac.getInstance("HmacSHA1"))
                        .thenThrow(new NoSuchAlgorithmException("absent"));

                assertThatThrownBy(() -> relais.accesPour("inf.tremblay"))
                        .isInstanceOf(IllegalStateException.class)
                        .hasCauseInstanceOf(NoSuchAlgorithmException.class);
            }
        }
    }

    @Nested
    @DisplayName("Jeton complété du relais")
    class JetonComplete {

        private final EmetteurJetonMedia livekit = mock(EmetteurJetonMedia.class);

        private JetonAccesMedia emis() {
            JetonAccesMedia jeton = new JetonAccesMedia("jwt", "appel-1", MAINTENANT,
                    "wss://media.exemple.quebec", true);
            when(livekit.emettre(any(), anyString(), anyBoolean())).thenReturn(jeton);
            return jeton;
        }

        @Test
        @DisplayName("le jeton part avec les accès au relais de son seul participant")
        void avecRelais() {
            JetonAccesMedia jeton = emis();

            JetonAccesMedia complete = new EmetteurJetonAvecRelais(livekit, relais(RELAIS_443))
                    .emettre(mock(SessionAppel.class), "inf.tremblay", true);

            assertThat(complete.jeton()).isEqualTo(jeton.jeton());
            assertThat(complete.relais()).singleElement()
                    .satisfies(a -> assertThat(a.utilisateur()).endsWith(":inf.tremblay"));
        }

        @Test
        @DisplayName("ADR-0182 : le jeton d'une salle de fil part aussi avec les accès au relais de son participant")
        void salleDeFilAvecRelais() {
            JetonAccesMedia jeton = new JetonAccesMedia("jwt", "echange-1", MAINTENANT, "wss://media.exemple.quebec",
                    true);
            when(livekit.emettrePourLaSalle("echange-1", "inf.tremblay", true)).thenReturn(jeton);

            JetonAccesMedia complete = new EmetteurJetonAvecRelais(livekit, relais(RELAIS_443))
                    .emettrePourLaSalle("echange-1", "inf.tremblay", true);

            assertThat(complete.nomDeSalle()).isEqualTo("echange-1");
            assertThat(complete.relais()).singleElement()
                    .satisfies(a -> assertThat(a.utilisateur()).endsWith(":inf.tremblay"));
        }

        @Test
        @DisplayName("sans relais déployé, le jeton reste tel que LiveKit l'a émis")
        void sansRelais() {
            JetonAccesMedia jeton = emis();

            assertThat(new EmetteurJetonAvecRelais(livekit, RelaisTurn.aucun())
                    .emettre(mock(SessionAppel.class), "inf.tremblay", true)).isEqualTo(jeton);
        }

        @Test
        @DisplayName("exige ses deux collaborateurs")
        void collaborateursExiges() {
            RelaisTurn aucun = RelaisTurn.aucun();
            assertThatThrownBy(() -> new EmetteurJetonAvecRelais(null, aucun))
                    .isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new EmetteurJetonAvecRelais(livekit, null))
                    .isInstanceOf(NullPointerException.class);
        }
    }
}
