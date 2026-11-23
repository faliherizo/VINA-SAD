package ca.vinaitsolution.telesoin.infrastructure.interfacage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.interfacage.FluxHl7;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Set;
import javax.net.ServerSocketFactory;
import javax.net.SocketFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** L'émission MLLP vers un système du réseau (critère 19.10, ADR-0066) : trame, accusé, injoignable, tronqué. */
@DisplayName("Émission MLLP (ADR-0066)")
class EmetteurMllpTest {

    private static EmetteurMllp emetteur(int port) {
        return new EmetteurMllp(new EmetteurMllp.Destination("127.0.0.1", port, StandardCharsets.UTF_8,
                Duration.ofSeconds(5), SocketFactory.getDefault()));
    }

    @Test
    @DisplayName("le message part encadré et l'accusé du destinataire revient tel quel")
    void accuse() throws IOException {
        FluxHl7 flux = new FluxHl7("dci-simule", IdentifiantEtablissement.capitaleNationale(), Set.of("TELESOIN"));
        try (EcouteurMllp dci = new EcouteurMllp(flux, new EcouteurMllp.Reglage(0, StandardCharsets.UTF_8, 4096,
                ServerSocketFactory.getDefault(), (f, taille) -> "trop"), (f, recu) -> "ACK:" + recu).demarrer()) {
            assertThat(emetteur(dci.port()).envoyer("MSH|Hélène")).isEqualTo("ACK:MSH|Hélène");
        }
    }

    @Test
    @DisplayName("injoignable, connexion close avant l'accusé, ou accusé tronqué : le destinataire n'a pas répondu")
    void sansReponse() throws IOException {
        int libre;
        try (ServerSocket temporaire = new ServerSocket(0)) {
            libre = temporaire.getLocalPort();
        }
        assertThatThrownBy(() -> emetteur(libre).envoyer("MSH|x")).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ne répond pas");
        for (byte[] reponse : new byte[][] {"bruit".getBytes(StandardCharsets.UTF_8),
                {0x0B, 'M', 'S', 'A'}, {'x', 0x0B, 'A', 'A'}}) {
            try (ServerSocket serveur = new ServerSocket(0)) {
                Thread.ofVirtual().start(() -> {
                    try (Socket connexion = serveur.accept()) {
                        connexion.getInputStream().read(new byte[64]);
                        connexion.getOutputStream().write(reponse);
                    } catch (IOException ignoree) {
                        // L'essai ne porte que sur ce que l'émetteur fait d'une réponse incomplète.
                    }
                });
                assertThatThrownBy(() -> emetteur(serveur.getLocalPort()).envoyer("MSH|x"))
                        .isInstanceOf(IllegalStateException.class);
            }
        }
    }
}
