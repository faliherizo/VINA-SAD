package ca.vinaitsolution.telesoin.infrastructure.securite;

import ca.vinaitsolution.telesoin.domain.identite.AttestationRefusee;
import ca.vinaitsolution.telesoin.domain.identite.AttestationRefusee.Motif;
import java.io.ByteArrayInputStream;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.interfaces.RSAPrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.time.Instant;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * La clef privée et le certificat qui authentifient la plateforme auprès d'un fournisseur ({@code private_key_jwt},
 * RFC 7523; ADR-0249), lus d'un texte PEM.
 *
 * <p>C'est la forme qu'Azure Key Vault rend d'un certificat dont la politique est {@code application/x-pem-file} :
 * la clef privée PKCS #8, puis le certificat et sa chaîne. Le pilote CSI du coffre la verse dans l'environnement du
 * processus; elle ne touche jamais la base ni le dépôt. RSA seulement : c'est ce qu'Entra ID accepte d'un client.
 */
public record CertificatDuClient(RSAPrivateKey cle, X509Certificate certificat) {

    /** RFC 7518 § 3.3 : RS256 exige une clef d'au moins 2048 bits. */
    static final int TAILLE_MINIMALE = 2048;

    private static final Pattern CLE = Pattern.compile(
            "-----BEGIN PRIVATE KEY-----([A-Za-z0-9+/=\\s]+)-----END PRIVATE KEY-----");
    private static final Pattern CERTIFICAT = Pattern.compile(
            "-----BEGIN CERTIFICATE-----([A-Za-z0-9+/=\\s]+)-----END CERTIFICATE-----");

    /** Lit la clef et le premier certificat; tout autre contenu est refusé, sans dire ce qui manquait. */
    public static CertificatDuClient lire(String pem) {
        Matcher cle = CLE.matcher(pem == null ? "" : pem);
        Matcher certificat = CERTIFICAT.matcher(pem == null ? "" : pem);
        if (!cle.find() || !certificat.find()) {
            throw new AttestationRefusee(Motif.CERTIFICAT_ILLISIBLE);
        }
        try {
            var privee = KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(octets(cle.group(1))));
            var lu = (X509Certificate) CertificateFactory.getInstance("X.509")
                    .generateCertificate(new ByteArrayInputStream(octets(certificat.group(1))));
            RSAPrivateKey rsa = (RSAPrivateKey) privee;
            if (rsa.getModulus().bitLength() < TAILLE_MINIMALE) {
                // Une clef plus courte serait refusée à la signature, en pleine connexion : elle l'est dès la lecture.
                throw new AttestationRefusee(Motif.CERTIFICAT_ILLISIBLE);
            }
            return new CertificatDuClient(rsa, lu);
        } catch (GeneralSecurityException | IllegalArgumentException | ClassCastException illisible) {
            throw new AttestationRefusee(Motif.CERTIFICAT_ILLISIBLE);
        }
    }

    public Instant echeance() {
        return certificat.getNotAfter().toInstant();
    }

    /** Empreinte du certificat, en base64url sans remplissage : {@code x5t} (SHA-1) ou {@code x5t#S256}. */
    public String empreinte(String algorithme) {
        try {
            return Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(MessageDigest.getInstance(algorithme).digest(certificat.getEncoded()));
        } catch (GeneralSecurityException indisponible) {
            throw new IllegalStateException("Empreinte du certificat impossible : " + algorithme, indisponible);
        }
    }

    private static byte[] octets(String base64) {
        return Base64.getMimeDecoder().decode(base64.replaceAll("\\s", ""));
    }
}
