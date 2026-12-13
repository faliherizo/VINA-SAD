package ca.vinaitsolution.telesoin.infrastructure.securite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.identite.AttestationRefusee;
import ca.vinaitsolution.telesoin.domain.identite.AttestationRefusee.Motif;
import ca.vinaitsolution.telesoin.domain.identite.ReferenceDeSecret;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jwt.SignedJWT;
import java.math.BigInteger;
import java.net.URI;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Le certificat du client tel que le coffre le livre, et l'assertion {@code private_key_jwt} qu'il signe (RFC 7523;
 * ADR-0249). Un certificat illisible doit être refusé à la lecture, jamais au milieu d'une connexion.
 */
@DisplayName("Certificat du client et assertion private_key_jwt (devis 18.12, ADR-0249)")
class CertificatDuClientTest {

    private static final Instant MAINTENANT = Instant.parse("2026-11-18T14:00:00Z");
    private static final CertificatDEssai VALABLE = new CertificatDEssai(MAINTENANT.plus(Duration.ofDays(365)));

    private static void illisible(String pem) {
        assertThatThrownBy(() -> CertificatDuClient.lire(pem)).isInstanceOf(AttestationRefusee.class)
                .extracting(erreur -> ((AttestationRefusee) erreur).motif()).isEqualTo(Motif.CERTIFICAT_ILLISIBLE);
    }

    @Nested
    @DisplayName("lecture du PEM livré par le coffre")
    class Lecture {

        @Test
        @DisplayName("clef PKCS #8 et certificat : échéance et empreintes base64url sans remplissage")
        void lisible() {
            CertificatDuClient lu = CertificatDuClient.lire(VALABLE.pem());
            assertThat(lu.certificat()).isEqualTo(VALABLE.certificat());
            assertThat(lu.echeance()).isEqualTo(MAINTENANT.plus(Duration.ofDays(365)));
            assertThat(lu.empreinte("SHA-1")).hasSize(27).doesNotContain("=", "+", "/");
            assertThat(lu.empreinte("SHA-256")).hasSize(43);
        }

        @Test
        @DisplayName("absent, sans clef, sans certificat, base64 altéré ou clef trop courte : illisible")
        void refuse() {
            String pem = VALABLE.pem();
            illisible(null);
            illisible("");
            illisible(pem.substring(pem.indexOf("-----BEGIN CERTIFICATE")));
            illisible(pem.substring(0, pem.indexOf("-----BEGIN CERTIFICATE")));
            illisible(pem.replaceFirst("-----BEGIN PRIVATE KEY-----\n...", "-----BEGIN PRIVATE KEY-----\nAAA"));
            illisible(new CertificatDEssai(MAINTENANT, 1024).pem());
        }

        @Test
        @DisplayName("un algorithme d'empreinte inconnu est une erreur de programmation, pas un refus")
        void empreinteInconnue() {
            assertThatThrownBy(() -> CertificatDuClient.lire(VALABLE.pem()).empreinte("MD-INCONNU"))
                    .isInstanceOf(IllegalStateException.class).hasMessageContaining("MD-INCONNU");
        }
    }

    @Nested
    @DisplayName("échéance lue au coffre")
    class Echeance {

        private final Map<String, String> environnement = new java.util.HashMap<>();
        private final CertificatsDuClientParLeCoffre certificats = new CertificatsDuClientParLeCoffre(
                new CoffreParVariablesDEnvironnement(environnement::get));

        @Test
        @DisplayName("l'échéance du certificat présent; rien s'il manque ou s'il est illisible")
        void echeance() {
            ReferenceDeSecret reference = new ReferenceDeSecret("env:OIDC_SQ_CN_CERTIFICAT");
            assertThat(certificats.echeance(reference)).isEmpty();
            environnement.put("OIDC_SQ_CN_CERTIFICAT", "pas un certificat");
            assertThat(certificats.echeance(reference)).isEmpty();
            environnement.put("OIDC_SQ_CN_CERTIFICAT", VALABLE.pem());
            assertThat(certificats.echeance(reference)).isEqualTo(Optional.of(MAINTENANT.plus(Duration.ofDays(365))));
        }
    }

    @Nested
    @DisplayName("assertion du client")
    class Assertion {

        private final AssertionDuClient assertion = new AssertionDuClient(new HorlogeReglable(MAINTENANT),
                new GenerateurDEtatSecurise());
        private final URI echange = URI.create("https://login.exemple/locataire/oauth2/v2.0/token");

        @Test
        @DisplayName("RS256, x5t et x5t#S256 du certificat; iss = sub = client; aud = l'adresse d'échange; 5 min")
        void signee() throws Exception {
            CertificatDuClient certificat = CertificatDuClient.lire(VALABLE.pem());
            SignedJWT jeton = SignedJWT.parse(assertion.signer(certificat, "telesoin", echange));
            assertThat(jeton.verify(new RSASSAVerifier((RSAPublicKey) VALABLE.certificat().getPublicKey()))).isTrue();
            assertThat(jeton.getHeader().getAlgorithm()).isEqualTo(JWSAlgorithm.RS256);
            assertThat(jeton.getHeader().toJSONObject()).containsEntry("x5t", certificat.empreinte("SHA-1"))
                    .containsEntry("x5t#S256", certificat.empreinte("SHA-256")).doesNotContainKey("jwk");
            var revendications = jeton.getJWTClaimsSet();
            assertThat(revendications.getIssuer()).isEqualTo("telesoin");
            assertThat(revendications.getSubject()).isEqualTo("telesoin");
            assertThat(revendications.getAudience()).containsExactly(echange.toString());
            assertThat(revendications.getIssueTime().toInstant()).isEqualTo(MAINTENANT);
            assertThat(revendications.getExpirationTime().toInstant()).isEqualTo(MAINTENANT.plus(AssertionDuClient.VIE));
            assertThat(revendications.getJWTID()).isNotBlank()
                    .isNotEqualTo(SignedJWT.parse(assertion.signer(certificat, "telesoin", echange))
                            .getJWTClaimsSet().getJWTID());
        }

        @Test
        @DisplayName("une clef que le fournisseur cryptographique rejette : erreur explicite, aucune assertion")
        void clefRejetee() {
            CertificatDuClient horsNorme = new CertificatDuClient(new ClefDemesuree(), VALABLE.certificat());
            assertThatThrownBy(() -> assertion.signer(horsNorme, "telesoin", echange))
                    .isInstanceOf(IllegalStateException.class).hasMessageContaining("assertion du client");
        }
    }

    /** Clef RSA dont le module dépasse ce que le fournisseur Java accepte (16 384 bits) : la signature échoue. */
    private static final class ClefDemesuree implements RSAPrivateKey {

        @Override
        public BigInteger getPrivateExponent() {
            return BigInteger.valueOf(3);
        }

        @Override
        public String getAlgorithm() {
            return "RSA";
        }

        @Override
        public String getFormat() {
            return null;
        }

        @Override
        public byte[] getEncoded() {
            return null;
        }

        @Override
        public BigInteger getModulus() {
            return BigInteger.ONE.shiftLeft(16_400).add(BigInteger.ONE);
        }
    }
}
