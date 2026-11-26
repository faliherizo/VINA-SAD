package ca.vinaitsolution.telesoin.infrastructure.transport;

import java.io.IOException;
import java.io.StringWriter;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.cert.X509Certificate;
import java.security.spec.ECGenParameterSpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.concurrent.atomic.AtomicLong;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.asn1.x509.BasicConstraints;
import org.bouncycastle.asn1.x509.Extension;
import org.bouncycastle.asn1.x509.GeneralName;
import org.bouncycastle.asn1.x509.GeneralNames;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.openssl.jcajce.JcaPEMWriter;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;

/**
 * Autorité d'essai produite en mémoire pour les essais des liens internes (ADR-0131) : elle signe des certificats de
 * serveur pour les noms demandés, et s'écrit en PEM comme le ferait {@code generer-certificats-d-essai.sh}.
 */
final class AutoriteDEssai {

    private static final AtomicLong NUMEROS = new AtomicLong(1);

    private final KeyPair cles;
    private final X509Certificate certificat;

    AutoriteDEssai() throws Exception {
        this.cles = paire();
        X500Name nom = new X500Name("CN=Autorite d'essai " + NUMEROS.getAndIncrement());
        Instant maintenant = Instant.now();
        JcaX509v3CertificateBuilder modele = new JcaX509v3CertificateBuilder(nom, numero(), Date.from(maintenant),
                Date.from(maintenant.plus(Duration.ofDays(1))), nom, cles.getPublic());
        modele.addExtension(Extension.basicConstraints, true, new BasicConstraints(true));
        this.certificat = signer(modele);
    }

    /** Le certificat de l'autorité, en PEM, dans un fichier temporaire. */
    Path ecrire() throws IOException {
        Path fichier = Files.createTempFile("autorite-d-essai", ".crt");
        fichier.toFile().deleteOnExit();
        StringWriter pem = new StringWriter();
        try (JcaPEMWriter ecrivain = new JcaPEMWriter(pem)) {
            ecrivain.writeObject(certificat);
        }
        Files.writeString(fichier, pem.toString());
        return fichier;
    }

    /** Un contexte TLS de serveur dont le certificat, signé par cette autorité, couvre le nom donné. */
    SSLContext serveur(String nomDNS) throws Exception {
        KeyPair clesDuServeur = paire();
        Instant maintenant = Instant.now();
        JcaX509v3CertificateBuilder modele = new JcaX509v3CertificateBuilder(
                new X500Name(certificat.getSubjectX500Principal().getName()), numero(), Date.from(maintenant),
                Date.from(maintenant.plus(Duration.ofDays(1))), new X500Name("CN=" + nomDNS),
                clesDuServeur.getPublic());
        modele.addExtension(Extension.subjectAlternativeName, false,
                new GeneralNames(new GeneralName(GeneralName.dNSName, nomDNS)));
        X509Certificate duServeur = signer(modele);
        KeyStore magasin = KeyStore.getInstance("PKCS12");
        magasin.load(null, null);
        magasin.setKeyEntry("serveur", clesDuServeur.getPrivate(), new char[0],
                new X509Certificate[] {duServeur, certificat});
        KeyManagerFactory gestion = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        gestion.init(magasin, new char[0]);
        SSLContext contexte = SSLContext.getInstance("TLS");
        contexte.init(gestion.getKeyManagers(), null, null);
        return contexte;
    }

    private X509Certificate signer(JcaX509v3CertificateBuilder modele) throws Exception {
        return new JcaX509CertificateConverter().getCertificate(
                modele.build(new JcaContentSignerBuilder("SHA256withECDSA").build(cles.getPrivate())));
    }

    private static KeyPair paire() throws Exception {
        KeyPairGenerator generateur = KeyPairGenerator.getInstance("EC");
        generateur.initialize(new ECGenParameterSpec("secp256r1"));
        return generateur.generateKeyPair();
    }

    private static BigInteger numero() {
        return BigInteger.valueOf(System.nanoTime());
    }
}
