package ca.vinaitsolution.telesoin.infrastructure.securite;

import java.io.IOException;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.math.BigInteger;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.cert.X509Certificate;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.concurrent.atomic.AtomicLong;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.openssl.jcajce.JcaPEMWriter;
import org.bouncycastle.operator.OperatorCreationException;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;

/**
 * Certificat de client auto-signé produit en mémoire, au moment de l'essai (ADR-0249) : la forme PEM qu'Azure Key
 * Vault rend d'un certificat — clef privée PKCS #8, puis certificat. Aucune clef n'est versionnée.
 */
public final class CertificatDEssai {

    private static final AtomicLong NUMEROS = new AtomicLong(1);

    private final KeyPair cles;
    private final X509Certificate certificat;

    public CertificatDEssai(Instant echeance) {
        this(echeance, 2048);
    }

    CertificatDEssai(Instant echeance, int taille) {
        try {
            KeyPairGenerator generateur = KeyPairGenerator.getInstance("RSA");
            generateur.initialize(taille);
            this.cles = generateur.generateKeyPair();
            X500Name nom = new X500Name("CN=telesoin-oidc-essai");
            JcaX509v3CertificateBuilder modele = new JcaX509v3CertificateBuilder(nom,
                    BigInteger.valueOf(NUMEROS.getAndIncrement()), Date.from(echeance.minusSeconds(86_400 * 400L)),
                    Date.from(echeance), nom, cles.getPublic());
            this.certificat = new JcaX509CertificateConverter().getCertificate(
                    modele.build(new JcaContentSignerBuilder("SHA256withRSA").build(cles.getPrivate())));
        } catch (GeneralSecurityException | OperatorCreationException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    public X509Certificate certificat() {
        return certificat;
    }

    /** Clef privée PKCS #8 puis certificat, comme le pilote CSI du coffre les verse dans l'environnement. */
    public String pem() {
        String cle = "-----BEGIN PRIVATE KEY-----\n"
                + Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(cles.getPrivate().getEncoded())
                + "\n-----END PRIVATE KEY-----\n";
        StringWriter ecrit = new StringWriter();
        try (JcaPEMWriter ecrivain = new JcaPEMWriter(ecrit)) {
            ecrivain.writeObject(certificat);
        } catch (IOException impossible) {
            throw new UncheckedIOException(impossible);
        }
        return cle + ecrit;
    }
}
