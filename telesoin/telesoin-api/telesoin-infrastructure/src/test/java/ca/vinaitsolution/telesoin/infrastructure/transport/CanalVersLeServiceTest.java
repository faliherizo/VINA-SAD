package ca.vinaitsolution.telesoin.infrastructure.transport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLHandshakeException;
import javax.net.ssl.SSLServerSocket;
import javax.net.ssl.SSLSocket;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Le canal vers un service interne (ADR-0131) contre un serveur TLS local : chiffré et vérifié, nom compris; refusé
 * pour une autre autorité, un autre nom, ou un service muet.
 */
@DisplayName("Canal vers un service interne : en clair, ou TLS vérifié nom compris (ADR-0131)")
class CanalVersLeServiceTest {

    private static final Duration DELAI = Duration.ofSeconds(5);
    private final ExecutorService serveurs = Executors.newCachedThreadPool();

    @AfterEach
    void arreter() {
        serveurs.shutdownNow();
    }

    /** Serveur TLS d'écho d'une ligne, sur la boucle locale; rend son port. */
    private int serveurTls(SSLContext contexte) throws IOException {
        SSLServerSocket ecoute = (SSLServerSocket) contexte.getServerSocketFactory()
                .createServerSocket(0, 5, InetAddress.getLoopbackAddress());
        ecoute.setEnabledProtocols(new String[] {"TLSv1.3", "TLSv1.2"});
        serveurs.submit(() -> {
            try (ecoute) {
                while (!Thread.currentThread().isInterrupted()) {
                    try (Socket client = ecoute.accept()) {
                        int octet = client.getInputStream().read();
                        client.getOutputStream().write(octet);
                        client.getOutputStream().flush();
                    } catch (IOException refusee) {
                        // Poignée de main refusée par le client : on attend le suivant.
                    }
                }
            }
            return null;
        });
        return ecoute.getLocalPort();
    }

    /** Serveur qui accepte la connexion TCP et ne répond jamais. */
    private int serveurMuet() throws IOException {
        ServerSocket ecoute = new ServerSocket(0, 5, InetAddress.getLoopbackAddress());
        serveurs.submit(() -> {
            try (ecoute; Socket client = ecoute.accept()) {
                Thread.sleep(30_000);
            }
            return null;
        });
        return ecoute.getLocalPort();
    }

    private static int portFerme() throws IOException {
        try (ServerSocket libere = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            return libere.getLocalPort();
        }
    }

    @Test
    @DisplayName("TLS vérifié : l'autorité attendue et le nom demandé ouvrent une connexion chiffrée en TLS 1.2+")
    void tlsVerifie() throws Exception {
        AutoriteDEssai autorite = new AutoriteDEssai();
        int port = serveurTls(autorite.serveur("localhost"));

        try (Socket connexion = new CanalTls(AutoriteDesLiensInternes.depuis(autorite.ecrire()))
                .ouvrir("localhost", port, DELAI)) {
            assertThat(((SSLSocket) connexion).getSession().getProtocol()).isIn("TLSv1.3", "TLSv1.2");
            OutputStream sortie = connexion.getOutputStream();
            sortie.write('T');
            sortie.flush();
            InputStream entree = connexion.getInputStream();
            assertThat(entree.read()).isEqualTo('T');
        }
    }

    @Test
    @DisplayName("un certificat d'une autre autorité est refusé à l'ouverture")
    void autreAutorite() throws Exception {
        int port = serveurTls(new AutoriteDEssai().serveur("localhost"));
        CanalTls canal = new CanalTls(AutoriteDesLiensInternes.depuis(new AutoriteDEssai().ecrire()));

        assertThatThrownBy(() -> canal.ouvrir("localhost", port, DELAI)).isInstanceOf(SSLHandshakeException.class);
    }

    @Test
    @DisplayName("un certificat de la bonne autorité, pour un autre nom, est refusé à l'ouverture")
    void autreNom() throws Exception {
        AutoriteDEssai autorite = new AutoriteDEssai();
        int port = serveurTls(autorite.serveur("autre-service"));
        CanalTls canal = new CanalTls(AutoriteDesLiensInternes.depuis(autorite.ecrire()));

        assertThatThrownBy(() -> canal.ouvrir("localhost", port, DELAI)).isInstanceOf(SSLHandshakeException.class)
                .hasStackTraceContaining("localhost");
    }

    @Test
    @DisplayName("un service qui ne répond pas à la poignée de main : délai dépassé, sans attente indéfinie")
    void serviceMuet() throws Exception {
        int port = serveurMuet();
        CanalTls canal = new CanalTls(AutoriteDesLiensInternes.depuis(new AutoriteDEssai().ecrire()));

        assertThatThrownBy(() -> canal.ouvrir("localhost", port, Duration.ofMillis(300)))
                .isInstanceOf(SocketTimeoutException.class);
    }

    @Test
    @DisplayName("un service injoignable lève une erreur d'entrée-sortie, en clair comme en TLS")
    void injoignable() throws Exception {
        int ferme = portFerme();
        CanalTls tls = new CanalTls(AutoriteDesLiensInternes.depuis(new AutoriteDEssai().ecrire()));

        assertThatThrownBy(() -> new CanalEnClair().ouvrir("127.0.0.1", ferme, DELAI)).isInstanceOf(IOException.class);
        assertThatThrownBy(() -> tls.ouvrir("127.0.0.1", ferme, DELAI)).isInstanceOf(IOException.class);
    }

    @Test
    @DisplayName("en clair : la connexion TCP s'ouvre telle quelle")
    void enClair() throws Exception {
        try (ServerSocket ecoute = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
             Socket connexion = new CanalEnClair().ouvrir("127.0.0.1", ecoute.getLocalPort(), DELAI)) {
            assertThat(connexion.isConnected()).isTrue();
            assertThat(connexion).isNotInstanceOf(SSLSocket.class);
        }
    }

    @Test
    @DisplayName("l'autorité se lit d'un fichier PEM; un fichier absent, vide ou invalide empêche le démarrage")
    void autoriteIllisible() throws Exception {
        Path vide = Files.createTempFile("autorite-vide", ".crt");
        Path invalide = Files.createTempFile("autorite-invalide", ".crt");
        Files.writeString(invalide, "-----BEGIN CERTIFICATE-----\npas du base64\n-----END CERTIFICATE-----\n",
                StandardCharsets.US_ASCII);
        try {
            assertThatThrownBy(() -> AutoriteDesLiensInternes.depuis(Path.of("/inexistant/ca.crt")))
                    .isInstanceOf(IllegalStateException.class).hasMessageContaining("illisible");
            assertThatThrownBy(() -> AutoriteDesLiensInternes.depuis(vide))
                    .isInstanceOf(IllegalStateException.class).hasMessageContaining("Aucun certificat");
            assertThatThrownBy(() -> AutoriteDesLiensInternes.depuis(invalide))
                    .isInstanceOf(IllegalStateException.class);
            assertThat(AutoriteDesLiensInternes.depuis(new AutoriteDEssai().ecrire()).confiance().getTrustManagers())
                    .isNotEmpty();
        } finally {
            Files.deleteIfExists(vide);
            Files.deleteIfExists(invalide);
        }
    }
}
