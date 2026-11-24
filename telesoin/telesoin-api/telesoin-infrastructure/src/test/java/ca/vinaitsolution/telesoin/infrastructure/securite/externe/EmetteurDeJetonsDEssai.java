package ca.vinaitsolution.telesoin.infrastructure.securite.externe;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import java.util.UUID;
import java.util.function.UnaryOperator;

/**
 * Émetteur de jetons OAuth2 d'essai, réel au sens du protocole (ADR-0096) : un serveur HTTP sur la boucle locale qui
 * publie sa découverte et ses clés, et signe en RS256 des jetons de client ({@code client_credentials}).
 *
 * <p>Il sert les essais unitaires de l'adaptateur et les scénarios BDD, qui ne démarrent pas de conteneur; l'essai
 * d'intégration, lui, s'adresse à un Keycloak réel. Les essais altèrent les revendications pour éprouver chaque refus.
 */
public final class EmetteurDeJetonsDEssai implements AutoCloseable {

    public static final String AUDIENCE = "telesoin-api-externe";

    /** Empreinte du certificat client d'essai, calculée par openssl : SHA-256 du DER, base64url sans remplissage. */
    public static final String EMPREINTE_DU_CERTIFICAT = "bjatbfXDZ6-y97b87GuU6PX89rnJDDHDPfJC-ZRKfqI";

    /**
     * Certificat client d'essai, autosigné (« CN=partenaire-alpha (essai) »). Public : il ne contient aucune clé privée,
     * qui n'a jamais été conservée — il ne sert qu'à calculer et comparer une empreinte.
     */
    public static final String CERTIFICAT_PEM = """
            -----BEGIN CERTIFICATE-----
            MIIDADCCAegCCQCnVYhHkyJpmjANBgkqhkiG9w0BAQsFADBCMSEwHwYDVQQDDBhw
            YXJ0ZW5haXJlLWFscGhhIChlc3NhaSkxHTAbBgNVBAoMFEJhYyBhIHNhYmxlIFRl
            bGVzb2luMB4XDTI2MTEyNDIwNDUzMFoXDTM2MTEyMTIwNDUzMFowQjEhMB8GA1UE
            AwwYcGFydGVuYWlyZS1hbHBoYSAoZXNzYWkpMR0wGwYDVQQKDBRCYWMgYSBzYWJs
            ZSBUZWxlc29pbjCCASIwDQYJKoZIhvcNAQEBBQADggEPADCCAQoCggEBANJ0MBFa
            7N7+/ihokp3xLMg3XjbNouIG4O/L+Ah6+vu/cpICzZptXvJgyQ5rDtZUq0giDO1I
            ylVZ437z1EI8g56olIADcgRJr8k8HKzYBrBSSXlHg+ah3HZzNijM6/zuhonOILcl
            IDi0UV3XBggT8wLR5jX5MIWYdSd3OBE0N42u/fuUGqcOR1nW+RTy69Zs/Aj8L8Tk
            pK2rkO8JMunrg9oSmCsxIviUI+5TfLPlTdGZqEwz9TWhs6NsLAq7EkuXOhRgy5a5
            GYQOp+c4YDFwTjoNT6I4Fyx01emNsd4wT3gA0B8HSsj1DwS40R/5PX8ECp0IeHiF
            VOqcaOP2QWFcOLUCAwEAATANBgkqhkiG9w0BAQsFAAOCAQEAPzStnrrfxvWO4Rfd
            hGP8tqWnp1nqEgooYLRmgrQQs+WyWCAAvtDR0Z5Wqb5JNxSLVlV2GchQBTIZzucj
            5QuRSpQ0GDCbKtuiPB2VIG1O20oSU0sCXSKxJNNTa2lEw3TiEw/3FxEtmCCmk574
            8/F4MnAhMPQMpYkUi/wHGkhgS7osPAgphOzyx7Zlfh/o1J20+gtWGhL4gS68AXFZ
            95WmDYTGIF31FoW7vW+FK6OgnpgauEI2rM1toe7hyjgFr5KJNlC8UbuKC7kY1Fp2
            NISVW9w5qqxbeWmz/Kfr+ZaKpS2IW05V3gMdup+TeFiptJs/3QIo3prx7/aL8HQK
            UWUkhQ==
            -----END CERTIFICATE-----
            """;

    /** Le certificat client d'essai en PEM encodé pour l'URL, comme le transmet un relais TLS. */
    public static String certificatEncodePourLUrl() {
        return java.net.URLEncoder.encode(CERTIFICAT_PEM, StandardCharsets.UTF_8);
    }

    private final HttpServer serveur;
    private final String emetteur;
    private final RSAKey clef;

    public EmetteurDeJetonsDEssai() {
        clef = nouvelleClef();
        try {
            serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (IOException impossible) {
            throw new UncheckedIOException(impossible);
        }
        emetteur = "http://127.0.0.1:" + serveur.getAddress().getPort() + "/realms/essai";
        serveur.createContext("/realms/essai/.well-known/openid-configuration", echange -> repondre(echange, """
                {"issuer":"%s","jwks_uri":"%s/clefs","token_endpoint":"%s/jeton",
                 "id_token_signing_alg_values_supported":["RS256"],"subject_types_supported":["public"],
                 "response_types_supported":["code"]}""".formatted(emetteur, emetteur, emetteur)));
        serveur.createContext("/realms/essai/clefs", echange -> repondre(echange,
                new JWKSet(clef.toPublicJWK()).toString()));
        serveur.start();
    }

    public String emetteur() {
        return emetteur;
    }

    /** Un jeton de client valide cinq minutes, pour l'audience de la plateforme. */
    public String jeton(String client, String scopes) {
        return jeton(client, scopes, UnaryOperator.identity());
    }

    /** Un jeton de client, ses revendications altérées : audience, émetteur, durée, liaison au certificat… */
    public String jeton(String client, String scopes, UnaryOperator<JWTClaimsSet.Builder> alteration) {
        Instant maintenant = Instant.now();
        JWTClaimsSet.Builder revendications = new JWTClaimsSet.Builder()
                .issuer(emetteur).audience(AUDIENCE).subject(UUID.randomUUID().toString())
                .issueTime(Date.from(maintenant)).expirationTime(Date.from(maintenant.plus(Duration.ofMinutes(5))))
                .claim("azp", client).claim("scope", scopes);
        return signer(alteration.apply(revendications).build());
    }

    /** Un jeton lié au certificat dont l'empreinte est donnée (RFC 8705). */
    public String jetonLie(String client, String scopes, String empreinte) {
        return jeton(client, scopes, revendications -> revendications.claim("cnf", Map.of("x5t#S256", empreinte)));
    }

    private String signer(JWTClaimsSet revendications) {
        try {
            SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(clef.getKeyID()).build(),
                    revendications);
            jwt.sign(new RSASSASigner(clef));
            return jwt.serialize();
        } catch (JOSEException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private static RSAKey nouvelleClef() {
        try {
            return new RSAKeyGenerator(2048).keyID("clef-essai").generate();
        } catch (JOSEException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private static void repondre(HttpExchange echange, String corps) throws IOException {
        byte[] octets = corps.getBytes(StandardCharsets.UTF_8);
        echange.getResponseHeaders().add("Content-Type", "application/json");
        echange.sendResponseHeaders(200, octets.length);
        echange.getResponseBody().write(octets);
        echange.close();
    }

    @Override
    public void close() {
        serveur.stop(0);
    }
}
