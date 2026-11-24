package ca.vinaitsolution.telesoin.infrastructure.signature.vinasign;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.signature.SignatureElectroniqueIndisponible;
import java.net.URI;
import java.security.KeyPair;
import java.security.interfaces.RSAPrivateKey;
import java.time.Clock;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

@DisplayName("Devis 4.8 — identité de Télésoin auprès de VinaSign (ADR-0093)")
class AccesVinaSignTest {

    static final URI SERVEUR = URI.create("http://vinasign.test");

    static String pem(KeyPair cles) {
        return "-----BEGIN PRIVATE KEY-----\n" + Base64.getMimeEncoder().encodeToString(cles.getPrivate().getEncoded())
                + "\n-----END PRIVATE KEY-----\n";
    }

    @Test
    @DisplayName("la clé privée se lit d'une PEM PKCS#8, retours de ligne compris")
    void clePem() {
        KeyPair cles = SignatureVinaSignSimuleeTest.paireRsa();
        assertThat(AccesVinaSign.clePrivee(pem(cles))).isEqualTo(cles.getPrivate());
    }

    @Test
    @DisplayName("une clé illisible est refusée au démarrage, sans en répéter le contenu")
    void cleIllisible() {
        assertThatThrownBy(() -> AccesVinaSign.clePrivee("pas une clé")).isInstanceOf(IllegalArgumentException.class)
                .hasMessage("La clé privée VinaSign n'est pas une clé RSA PKCS#8 en PEM.");
        assertThatThrownBy(() -> AccesVinaSign.clePrivee("-----BEGIN PRIVATE KEY-----QUJD-----END PRIVATE KEY-----"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("émetteur et identifiant de l'application sont exigés; un kid vide vaut absent")
    void exigences() {
        RSAPrivateKey cle = (RSAPrivateKey) SignatureVinaSignSimuleeTest.paireRsa().getPrivate();
        assertThat(new AccesVinaSign(SERVEUR, "e", "c", cle, Optional.of(" ")).kid()).isEmpty();
        assertThat(new AccesVinaSign(SERVEUR, "e", "c", cle, null).kid()).isEmpty();
        assertThatThrownBy(() -> new AccesVinaSign(SERVEUR, " ", "c", cle, Optional.empty()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AccesVinaSign(SERVEUR, "e", "", cle, Optional.empty()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AccesVinaSign(SERVEUR, null, "c", cle, Optional.empty()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AccesVinaSign(SERVEUR, "e", null, cle, Optional.empty()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("une clé qui ne signe pas l'assertion rend la signature indisponible")
    void cleInutilisable() {
        RSAPrivateKey courte = new RSAPrivateKey() {
            @Override
            public java.math.BigInteger getPrivateExponent() {
                return java.math.BigInteger.ONE;
            }

            @Override
            public String getAlgorithm() {
                return "RSA";
            }

            @Override
            public String getFormat() {
                return "PKCS#8";
            }

            @Override
            public byte[] getEncoded() {
                return new byte[0];
            }

            @Override
            public java.math.BigInteger getModulus() {
                return java.math.BigInteger.valueOf(15);
            }
        };
        AccesVinaSign acces = new AccesVinaSign(SERVEUR, "e", "c", courte, Optional.empty());
        JetonsVinaSign jetons = new JetonsVinaSign(acces, RestClient.create(), Clock.systemUTC(), UUID::randomUUID);
        assertThatThrownBy(jetons::assertion).isInstanceOf(SignatureElectroniqueIndisponible.class);
    }
}
