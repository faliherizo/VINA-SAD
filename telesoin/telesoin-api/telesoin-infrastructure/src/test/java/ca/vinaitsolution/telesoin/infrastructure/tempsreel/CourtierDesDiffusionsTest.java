package ca.vinaitsolution.telesoin.infrastructure.tempsreel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.infrastructure.transport.AutoriteDesLiensInternes;
import io.netty.buffer.ByteBufAllocator;
import io.netty.handler.ssl.SslContext;
import io.netty.handler.ssl.SslHandler;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.util.Base64;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.config.StompBrokerRelayRegistration;
import reactor.netty.tcp.TcpClient;

/** Le choix du courtier des diffusions, et le lien vers le courtier externe (ADR-0131). */
@DisplayName("Courtier des diffusions temps réel : en mémoire, ou relais vers un courtier externe (ADR-0131)")
class CourtierDesDiffusionsTest {

    /** Une autorité réelle, tirée du magasin de la JVM et écrite en PEM : seule sa forme importe ici. */
    private static AutoriteDesLiensInternes autorite() throws Exception {
        KeyStore magasin = KeyStore.getInstance(KeyStore.getDefaultType());
        try (var flux = Files.newInputStream(Path.of(System.getProperty("java.home"), "lib", "security", "cacerts"))) {
            magasin.load(flux, null);
        }
        Certificate certificat = magasin.getCertificate(magasin.aliases().nextElement());
        Path fichier = Files.createTempFile("autorite-courtier", ".crt");
        fichier.toFile().deleteOnExit();
        Files.writeString(fichier, "-----BEGIN CERTIFICATE-----\n"
                + Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(certificat.getEncoded())
                + "\n-----END CERTIFICATE-----\n");
        return AutoriteDesLiensInternes.depuis(fichier);
    }

    private static RelaisVersUnCourtierExterne.Acces acces(Optional<AutoriteDesLiensInternes> autorite) {
        return new RelaisVersUnCourtierExterne.Acces("courtier-temps-reel", 61614, "telesoin", "secret-du-courtier",
                autorite);
    }

    @Test
    @DisplayName("en mémoire : le courtier simple de Spring, pour /topic et /queue")
    void enMemoire() {
        MessageBrokerRegistry registre = mock(MessageBrokerRegistry.class);

        new CourtierEnMemoire().configurer(registre);

        verify(registre).enableSimpleBroker("/topic", "/queue");
    }

    @Test
    @DisplayName("relais : /topic et /queue vers le courtier, identifiants, et files individuelles entre instances")
    void relais() {
        MessageBrokerRegistry registre = mock(MessageBrokerRegistry.class);
        StompBrokerRelayRegistration inscription = mock(StompBrokerRelayRegistration.class, RETURNS_SELF);
        when(registre.enableStompBrokerRelay("/topic", "/queue")).thenReturn(inscription);

        new RelaisVersUnCourtierExterne(acces(Optional.empty())).configurer(registre);

        verify(inscription).setTcpClient(any());
        verify(inscription).setSystemLogin("telesoin");
        verify(inscription).setSystemPasscode("secret-du-courtier");
        verify(inscription).setClientLogin("telesoin");
        verify(inscription).setClientPasscode("secret-du-courtier");
        verify(inscription).setUserDestinationBroadcast(RelaisVersUnCourtierExterne.DESTINATAIRES_DISTANTS);
        verify(inscription).setUserRegistryBroadcast(RelaisVersUnCourtierExterne.REGISTRE_DES_UTILISATEURS);
    }

    @Test
    @DisplayName("sans autorité, le client TCP joint le courtier en clair; avec, en TLS")
    void clientTcp() throws Exception {
        TcpClient clair = new RelaisVersUnCourtierExterne(acces(Optional.empty())).joindre(TcpClient.create());
        TcpClient chiffre = new RelaisVersUnCourtierExterne(acces(Optional.of(autorite()))).joindre(TcpClient.create());

        assertThat(clair.configuration().isSecure()).isFalse();
        assertThat(chiffre.configuration().isSecure()).isTrue();
    }

    @Test
    @DisplayName("le contexte TLS du courtier est un client TLS 1.2+, et il exige le nom du courtier")
    void contexteEtNom() throws Exception {
        SslContext contexte = RelaisVersUnCourtierExterne.contexte(autorite());
        SslHandler gestionnaire = contexte.newHandler(ByteBufAllocator.DEFAULT, "courtier-temps-reel", 61614);

        RelaisVersUnCourtierExterne.exigerLeNom(gestionnaire);

        assertThat(contexte.isClient()).isTrue();
        assertThat(gestionnaire.engine().getEnabledProtocols()).containsOnly("TLSv1.3", "TLSv1.2");
        assertThat(gestionnaire.engine().getSSLParameters().getEndpointIdentificationAlgorithm()).isEqualTo("HTTPS");
    }

    @Test
    @DisplayName("l'accès exige un hôte et un port valides, et ne livre jamais son mot de passe")
    void acces() {
        assertThatThrownBy(() -> new RelaisVersUnCourtierExterne.Acces(" ", 61614, "u", "m", Optional.empty()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RelaisVersUnCourtierExterne.Acces(null, 61614, "u", "m", Optional.empty()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RelaisVersUnCourtierExterne.Acces("h", 0, "u", "m", Optional.empty()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RelaisVersUnCourtierExterne.Acces("h", 65_536, "u", "m", Optional.empty()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RelaisVersUnCourtierExterne.Acces("h", 1, null, "m", Optional.empty()))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new RelaisVersUnCourtierExterne(null)).isInstanceOf(NullPointerException.class);
        assertThat(acces(Optional.empty()).toString()).contains("courtier-temps-reel").contains("chiffre=false")
                .doesNotContain("secret-du-courtier");
    }
}
