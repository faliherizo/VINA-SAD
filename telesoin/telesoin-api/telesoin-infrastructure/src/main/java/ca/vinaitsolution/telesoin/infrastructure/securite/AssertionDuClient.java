package ca.vinaitsolution.telesoin.infrastructure.securite;

import ca.vinaitsolution.telesoin.domain.identite.GenerateurDEtat;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.util.Base64URL;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

/**
 * L'assertion signée par laquelle la plateforme s'authentifie à l'échange du code, à la place d'un secret partagé
 * ({@code private_key_jwt} : RFC 7523 § 2.2, OpenID Connect Core 1.0 § 9; ADR-0249).
 *
 * <p>Émetteur et sujet : l'identifiant du client. Audience : l'adresse d'échange du fournisseur, et elle seule — une
 * assertion captive ne vaut pas ailleurs. Identifiant unique ({@code jti}) et vie de cinq minutes : elle ne se rejoue
 * pas. L'en-tête désigne le certificat par ses empreintes ({@code x5t} pour Entra ID, {@code x5t#S256} pour les
 * autres), jamais par la clef privée, qui ne quitte pas le processus.
 */
public class AssertionDuClient {

    public static final String TYPE = "urn:ietf:params:oauth:client-assertion-type:jwt-bearer";

    static final Duration VIE = Duration.ofMinutes(5);

    private final Clock horloge;
    private final GenerateurDEtat generateur;

    public AssertionDuClient(Clock horloge, GenerateurDEtat generateur) {
        this.horloge = horloge;
        this.generateur = generateur;
    }

    public String signer(CertificatDuClient certificat, String client, URI adresseDEchange) {
        Instant maintenant = horloge.instant();
        JWTClaimsSet revendications = new JWTClaimsSet.Builder().issuer(client).subject(client)
                .audience(adresseDEchange.toString()).jwtID(generateur.etat()).issueTime(Date.from(maintenant))
                .notBeforeTime(Date.from(maintenant)).expirationTime(Date.from(maintenant.plus(VIE))).build();
        @SuppressWarnings("deprecation") // x5t (SHA-1) reste exigé par Entra ID pour les assertions de client
        JWSHeader entete = new JWSHeader.Builder(JWSAlgorithm.RS256)
                .x509CertThumbprint(new Base64URL(certificat.empreinte("SHA-1")))
                .x509CertSHA256Thumbprint(new Base64URL(certificat.empreinte("SHA-256")))
                .build();
        SignedJWT assertion = new SignedJWT(entete, revendications);
        try {
            assertion.sign(new RSASSASigner(certificat.cle()));
        } catch (JOSEException impossible) {
            throw new IllegalStateException("Signature de l'assertion du client impossible.", impossible);
        }
        return assertion.serialize();
    }
}
