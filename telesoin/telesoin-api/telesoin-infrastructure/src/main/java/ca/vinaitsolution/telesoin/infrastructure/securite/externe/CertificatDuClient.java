package ca.vinaitsolution.telesoin.infrastructure.securite.externe;

import jakarta.servlet.http.HttpServletRequest;
import java.io.ByteArrayInputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.Base64;
import java.util.Optional;

/**
 * Empreinte du certificat client présenté à la connexion, au format de la liaison des jetons (RFC 8705 § 3.1) :
 * SHA-256 de l'encodage DER, en base64url sans remplissage — la valeur que l'émetteur inscrit en {@code cnf.x5t#S256}.
 *
 * <p>Deux sources, dans cet ordre : le certificat de la connexion TLS que le serveur a lui-même terminée; sinon,
 * seulement si la configuration le nomme, l'en-tête où le relais TLS le transmet. Cet en-tête n'est digne de foi que
 * si le relais efface toute valeur reçue du client : c'est une condition du déploiement, écrite dans l'ADR-0096.
 */
public final class CertificatDuClient {

    static final String ATTRIBUT_TLS = "jakarta.servlet.request.X509Certificate";

    private final Optional<String> enTete;

    public CertificatDuClient(Optional<String> enTete) {
        this.enTete = enTete;
    }

    /** L'empreinte du certificat présenté avec cette requête, s'il y en a un lisible. */
    public Optional<String> empreinte(HttpServletRequest requete) {
        if (requete.getAttribute(ATTRIBUT_TLS) instanceof X509Certificate[] chaine && chaine.length > 0) {
            return empreinteDe(chaine[0]);
        }
        return enTete.map(requete::getHeader).filter(valeur -> !valeur.isBlank()).flatMap(CertificatDuClient::lire)
                .flatMap(CertificatDuClient::empreinteDe);
    }

    /* PEM encodé pour l'URL, comme le transmettent nginx ($ssl_client_escaped_cert) et la plupart des relais. */
    private static Optional<X509Certificate> lire(String valeur) {
        try {
            byte[] pem = URLDecoder.decode(valeur, StandardCharsets.UTF_8).getBytes(StandardCharsets.US_ASCII);
            return Optional.of((X509Certificate) CertificateFactory.getInstance("X.509")
                    .generateCertificate(new ByteArrayInputStream(pem)));
        } catch (GeneralSecurityException | IllegalArgumentException illisible) {
            return Optional.empty();
        }
    }

    static Optional<String> empreinteDe(X509Certificate certificat) {
        try {
            byte[] condense = MessageDigest.getInstance("SHA-256").digest(certificat.getEncoded());
            return Optional.of(Base64.getUrlEncoder().withoutPadding().encodeToString(condense));
        } catch (GeneralSecurityException illisible) {
            return Optional.empty();
        }
    }
}
