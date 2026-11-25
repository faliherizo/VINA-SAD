package ca.vinaitsolution.telesoin.infrastructure.securite.externe;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

@DisplayName("Empreinte du certificat client, au format de la liaison des jetons (RFC 8705)")
class CertificatDuClientTest {

    /** Empreinte du certificat d'essai, calculée par openssl : SHA-256 du DER, base64url sans remplissage. */
    static final String EMPREINTE = EmetteurDeJetonsDEssai.EMPREINTE_DU_CERTIFICAT;

    static String pem() {
        return EmetteurDeJetonsDEssai.CERTIFICAT_PEM;
    }

    static String pemEncodePourLUrl() {
        return EmetteurDeJetonsDEssai.certificatEncodePourLUrl();
    }

    private static X509Certificate certificat() throws CertificateException {
        return (X509Certificate) CertificateFactory.getInstance("X.509")
                .generateCertificate(new java.io.ByteArrayInputStream(pem().getBytes(StandardCharsets.US_ASCII)));
    }

    @Test
    @DisplayName("lit le certificat de la connexion TLS, avant tout en-tête")
    void connexionTls() throws CertificateException {
        MockHttpServletRequest requete = new MockHttpServletRequest();
        requete.setAttribute(CertificatDuClient.ATTRIBUT_TLS, new X509Certificate[] {certificat()});
        requete.addHeader("X-Certificat", "illisible");

        assertThat(new CertificatDuClient(Optional.of("X-Certificat")).empreinte(requete)).contains(EMPREINTE);
    }

    @Test
    @DisplayName("lit l'en-tête du relais seulement s'il est configuré, et ignore un contenu illisible")
    void enTeteDuRelais() {
        MockHttpServletRequest requete = new MockHttpServletRequest();
        requete.addHeader("X-Certificat", pemEncodePourLUrl());

        assertThat(new CertificatDuClient(Optional.of("X-Certificat")).empreinte(requete)).contains(EMPREINTE);
        assertThat(new CertificatDuClient(Optional.empty()).empreinte(requete))
                .as("un en-tête que la configuration ne nomme pas n'est pas digne de foi").isEmpty();

        MockHttpServletRequest illisible = new MockHttpServletRequest();
        illisible.addHeader("X-Certificat", "-----BEGIN CERTIFICATE-----%0Aabc");
        assertThat(new CertificatDuClient(Optional.of("X-Certificat")).empreinte(illisible)).isEmpty();
        MockHttpServletRequest malEncode = new MockHttpServletRequest();
        malEncode.addHeader("X-Certificat", "%zz");
        assertThat(new CertificatDuClient(Optional.of("X-Certificat")).empreinte(malEncode)).isEmpty();
        MockHttpServletRequest vide = new MockHttpServletRequest();
        vide.addHeader("X-Certificat", " ");
        assertThat(new CertificatDuClient(Optional.of("X-Certificat")).empreinte(vide)).isEmpty();
        assertThat(new CertificatDuClient(Optional.of("X-Certificat")).empreinte(new MockHttpServletRequest())).isEmpty();
        MockHttpServletRequest chaineVide = new MockHttpServletRequest();
        chaineVide.setAttribute(CertificatDuClient.ATTRIBUT_TLS, new X509Certificate[0]);
        assertThat(new CertificatDuClient(Optional.empty()).empreinte(chaineVide)).isEmpty();
    }

    @Test
    @DisplayName("un certificat qui ne se laisse pas encoder n'a pas d'empreinte")
    void nonEncodable() throws CertificateException {
        X509Certificate defectueux = org.mockito.Mockito.mock(X509Certificate.class);
        org.mockito.Mockito.when(defectueux.getEncoded())
                .thenThrow(new java.security.cert.CertificateEncodingException("illisible"));

        assertThat(CertificatDuClient.empreinteDe(defectueux)).isEmpty();
    }
}
