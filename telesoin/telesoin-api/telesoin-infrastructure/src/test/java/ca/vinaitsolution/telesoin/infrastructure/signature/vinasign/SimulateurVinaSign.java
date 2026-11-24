package ca.vinaitsolution.telesoin.infrastructure.signature.vinasign;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.interfaces.RSAPublicKey;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/**
 * Simulateur de VinaSign fidèle au contrat de son API v1 (VS-012, VS-034, VS-036), pour les chemins qu'on ne peut
 * provoquer sur le vrai serveur : point de jeton qui refuse, jeton révoqué, panne, réponse vide. Il vérifie
 * l'assertion de Télésoin comme VinaSign — signature RS256 par la clé enregistrée, émetteur, audience, sujet — et
 * n'accepte l'API qu'avec le jeton qu'il a émis. Sa « signature » lie l'empreinte; ce n'est pas un CMS.
 */
final class SimulateurVinaSign implements AutoCloseable {

    enum Panne { AUCUNE, JETON_REFUSE, JETON_VIDE, JETON_REVOQUE, SERVEUR_EN_PANNE, SANS_SIGNATURE, CORPS_VIDE,
        SANS_SIGNATAIRE }

    static final String EMETTEUR = "http://vinasign.simule";
    static final String CLIENT = "telesoin-essai";

    private static final ObjectMapper JSON = new ObjectMapper();

    private final HttpServer serveur;
    private final RSAPublicKey clePublique;
    private final AtomicInteger jetonsEmis = new AtomicInteger();
    private volatile Panne panne = Panne.AUCUNE;
    private volatile String dernierKid;

    SimulateurVinaSign(RSAPublicKey clePublique) throws IOException {
        this.clePublique = clePublique;
        serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        serveur.createContext("/oauth2/token", this::jeton);
        serveur.createContext("/api/v1/empreintes/signature", this::signer);
        serveur.createContext("/api/v1/verifications", this::verifier);
        serveur.start();
    }

    URI adresse() {
        return URI.create("http://127.0.0.1:" + serveur.getAddress().getPort());
    }

    void panne(Panne laquelle) {
        panne = laquelle;
    }

    int jetonsEmis() {
        return jetonsEmis.get();
    }

    String dernierKid() {
        return dernierKid;
    }

    private void jeton(HttpExchange echange) throws IOException {
        Map<String, String> formulaire = formulaire(new String(echange.getRequestBody().readAllBytes(),
                StandardCharsets.UTF_8));
        if (panne == Panne.JETON_REFUSE || !assertionValide(formulaire)) {
            repondre(echange, 401, Map.of("error", "invalid_client"));
            return;
        }
        if (panne == Panne.JETON_VIDE) {
            repondre(echange, 200, Map.of("token_type", "Bearer"));
            return;
        }
        repondre(echange, 200, Map.of("access_token", "jeton-" + jetonsEmis.incrementAndGet(), "token_type", "Bearer",
                "expires_in", 299, "scope", formulaire.get("scope")));
    }

    private boolean assertionValide(Map<String, String> formulaire) {
        try {
            SignedJWT assertion = SignedJWT.parse(formulaire.get("client_assertion"));
            dernierKid = assertion.getHeader().getKeyID();
            return "client_credentials".equals(formulaire.get("grant_type"))
                    && CLIENT.equals(formulaire.get("client_id")) && "empreintes-signer".equals(formulaire.get("scope"))
                    && assertion.verify(new RSASSAVerifier(clePublique))
                    && CLIENT.equals(assertion.getJWTClaimsSet().getIssuer())
                    && CLIENT.equals(assertion.getJWTClaimsSet().getSubject())
                    && assertion.getJWTClaimsSet().getAudience().equals(List.of(EMETTEUR))
                    && assertion.getJWTClaimsSet().getJWTID() != null;
        } catch (Exception illisible) {
            return false;
        }
    }

    private void signer(HttpExchange echange) throws IOException {
        String autorisation = echange.getRequestHeaders().getFirst("Authorization");
        if (panne == Panne.JETON_REVOQUE || autorisation == null || !autorisation.matches("Bearer jeton-\\d+")) {
            repondre(echange, 401, Map.of("status", 401));
            return;
        }
        if (panne == Panne.SERVEUR_EN_PANNE) {
            repondre(echange, 503, Map.of("status", 503));
            return;
        }
        if (panne == Panne.CORPS_VIDE) {
            echange.sendResponseHeaders(200, -1);
            echange.close();
            return;
        }
        String sha256 = JSON.readTree(echange.getRequestBody()).path("sha256").asText();
        if (panne == Panne.SANS_SIGNATURE) {
            repondre(echange, 200, Map.of("horodatee", false));
            return;
        }
        repondre(echange, 200, Map.of("cms", Base64.getEncoder().encodeToString(("simule:" + sha256)
                .getBytes(StandardCharsets.UTF_8)), "horodatee", true));
    }

    private void verifier(HttpExchange echange) throws IOException {
        JsonNode corps = JSON.readTree(echange.getRequestBody());
        String signe = new String(Base64.getDecoder().decode(corps.path("cms").asText()), StandardCharsets.UTF_8);
        boolean integre = signe.equals("simule:" + corps.path("sha256").asText());
        if (panne == Panne.SANS_SIGNATAIRE) {
            repondre(echange, 200, Map.of("integre", integre, "signatures", List.of()));
            return;
        }
        repondre(echange, 200, Map.of("integre", integre, "niveau", "CAdES-B-T", "signatures", List.of(Map.of(
                "signataire", "CN=Cachet simulé", "valide", integre, "horodatage", "2026-11-24T19:50:45Z",
                "horodatageDeDocument", false))));
    }

    private static Map<String, String> formulaire(String corps) {
        return Arrays.stream(corps.split("&")).map(paire -> paire.split("=", 2)).collect(Collectors.toMap(
                paire -> URLDecoder.decode(paire[0], StandardCharsets.UTF_8),
                paire -> URLDecoder.decode(paire[1], StandardCharsets.UTF_8)));
    }

    private static void repondre(HttpExchange echange, int statut, Object corps) throws IOException {
        byte[] octets = JSON.writeValueAsBytes(corps);
        echange.getResponseHeaders().add("Content-Type", statut >= 400 ? "application/problem+json" : "application/json");
        echange.sendResponseHeaders(statut, octets.length);
        echange.getResponseBody().write(octets);
        echange.close();
    }

    @Override
    public void close() {
        serveur.stop(0);
    }
}
