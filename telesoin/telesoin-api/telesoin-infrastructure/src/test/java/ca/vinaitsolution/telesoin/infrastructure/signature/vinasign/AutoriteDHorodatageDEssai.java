package ca.vinaitsolution.telesoin.infrastructure.signature.vinasign;

import java.math.BigInteger;
import java.security.KeyPair;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import org.bouncycastle.asn1.ASN1ObjectIdentifier;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.asn1.x509.BasicConstraints;
import org.bouncycastle.asn1.x509.ExtendedKeyUsage;
import org.bouncycastle.asn1.x509.Extension;
import org.bouncycastle.asn1.x509.KeyPurposeId;
import org.bouncycastle.cert.jcajce.JcaCertStore;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.cms.jcajce.JcaSimpleSignerInfoGeneratorBuilder;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;
import org.bouncycastle.tsp.TSPAlgorithms;
import org.bouncycastle.tsp.TimeStampRequest;
import org.bouncycastle.tsp.TimeStampRequestGenerator;
import org.bouncycastle.tsp.TimeStampToken;
import org.bouncycastle.tsp.TimeStampTokenGenerator;

/**
 * Une autorité d'horodatage en mémoire, pour les essais (US-653) : sa racine, son certificat d'horodatage et de vrais
 * jetons RFC 3161 signés. Rien n'est versionné : les clés naissent à chaque exécution.
 */
final class AutoriteDHorodatageDEssai {

    private static final ASN1ObjectIdentifier POLITIQUE = new ASN1ObjectIdentifier("1.3.6.1.4.1.32473.1.2");
    private static final String ALGORITHME = "SHA256withRSA";

    private final X509Certificate racine;
    private final X509Certificate certificat;
    private final KeyPair cles = SignatureVinaSignSimuleeTest.paireRsa();

    AutoriteDHorodatageDEssai(String nom) {
        KeyPair clesDeLaRacine = SignatureVinaSignSimuleeTest.paireRsa();
        X500Name racineNommee = new X500Name("CN=Racine " + nom);
        racine = certifier(racineNommee, racineNommee, clesDeLaRacine, clesDeLaRacine, true);
        certificat = certifier(racineNommee, new X500Name("CN=Horodatage " + nom), cles, clesDeLaRacine, false);
    }

    private static X509Certificate certifier(X500Name emetteur, X500Name sujet, KeyPair cles, KeyPair signataire,
                                             boolean autorite) {
        Instant debut = Instant.parse("2026-01-01T00:00:00Z");
        try {
            JcaX509v3CertificateBuilder certificat = new JcaX509v3CertificateBuilder(emetteur,
                    BigInteger.valueOf(autorite ? 1 : 2), Date.from(debut),
                    Date.from(debut.plus(Duration.ofDays(365))), sujet, cles.getPublic());
            certificat.addExtension(Extension.basicConstraints, true, new BasicConstraints(autorite));
            if (!autorite) {
                certificat.addExtension(Extension.extendedKeyUsage, true,
                        new ExtendedKeyUsage(KeyPurposeId.id_kp_timeStamping));
            }
            return new JcaX509CertificateConverter().getCertificate(certificat.build(
                    new JcaContentSignerBuilder(ALGORITHME).build(signataire.getPrivate())));
        } catch (Exception impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    Set<X509Certificate> ancres() {
        return Set.of(racine);
    }

    String pem() {
        try {
            return "-----BEGIN CERTIFICATE-----\n" + Base64.getMimeEncoder().encodeToString(racine.getEncoded())
                    + "\n-----END CERTIFICATE-----\n";
        } catch (java.security.cert.CertificateEncodingException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    /** Un jeton sur cette empreinte hexadécimale, avec le certificat de l'autorité. */
    String jeton(String sha256, Instant le) {
        return jeton(sha256, le, true);
    }

    String jeton(String sha256, Instant le, boolean avecCertificat) {
        return jeton(HexFormat.of().parseHex(sha256), TSPAlgorithms.SHA256, le, avecCertificat);
    }

    String jeton(byte[] condensat, ASN1ObjectIdentifier algorithme, Instant le, boolean avecCertificat) {
        try {
            TimeStampTokenGenerator generateur = new TimeStampTokenGenerator(new JcaSimpleSignerInfoGeneratorBuilder()
                    .build(ALGORITHME, cles.getPrivate(), certificat),
                    new JcaDigestCalculatorProviderBuilder().build().get(new org.bouncycastle.asn1.x509
                            .AlgorithmIdentifier(TSPAlgorithms.SHA256)), POLITIQUE);
            TimeStampRequestGenerator demandes = new TimeStampRequestGenerator();
            if (avecCertificat) {
                generateur.addCertificates(new JcaCertStore(List.of(certificat)));
                demandes.setCertReq(true);
            }
            TimeStampRequest demande = demandes.generate(algorithme, condensat);
            TimeStampToken jeton = generateur.generate(demande, BigInteger.TEN, Date.from(le));
            return Base64.getEncoder().encodeToString(jeton.getEncoded());
        } catch (Exception impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
