package ca.vinaitsolution.telesoin.infrastructure.signature.vinasign;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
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
import java.time.Instant;
import java.time.temporal.ChronoUnit;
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
        SANS_SIGNATAIRE, ATTESTATION_REFUSEE, AUTRE_EMPREINTE }

    /** Une enveloppe « empreinte » du simulateur (VS-020 à VS-046) : référence, signataire, statuts, événements. */
    private record Enveloppe(String id, String reference, String signataire, String sujet, String niveau, String statut,
                             String statutDuSignataire, String signeeLe) {

        Enveloppe avec(String nouveauStatut, String nouveauStatutDuSignataire, String le) {
            return new Enveloppe(id, reference, signataire, sujet, niveau, nouveauStatut, nouveauStatutDuSignataire, le);
        }
    }

    static final String EMETTEUR = "http://vinasign.simule";
    static final String CLIENT = "telesoin-essai";
    /** L'instant qu'attestent les jetons d'horodatage du simulateur. */
    static final Instant HORODATAGE = Instant.parse("2026-12-15T21:59:58Z");
    private static final java.util.Set<String> PORTEES_DE_SERVICE = java.util.Set.of("empreintes-signer", "horodatage");

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();

    private final HttpServer serveur;
    private final RSAPublicKey clePublique;
    private final AutoriteDHorodatageDEssai horodatage = new AutoriteDHorodatageDEssai("simulé");
    private final AtomicInteger jetonsEmis = new AtomicInteger();
    private volatile Panne panne = Panne.AUCUNE;
    private volatile String dernierKid;
    private final java.util.Map<String, Enveloppe> enveloppes = new java.util.concurrent.ConcurrentHashMap<>();
    private volatile String derniereAttestation;
    private volatile String derniereReference;
    private volatile JsonNode dernierCorpsDEnveloppe;
    private volatile JsonNode dernierSignataire;

    SimulateurVinaSign(RSAPublicKey clePublique) throws IOException {
        this.clePublique = clePublique;
        serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        serveur.createContext("/oauth2/token", this::jeton);
        serveur.createContext("/api/v1/empreintes/signature", this::signer);
        serveur.createContext("/api/v1/timestamps", this::horodater);
        serveur.createContext("/api/v1/verifications", this::verifier);
        serveur.createContext("/api/v1/envelopes", this::enveloppes);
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
        repondre(echange, 200, Map.of("access_token", "jeton-" + jetonsEmis.incrementAndGet() + "-"
                + formulaire.get("scope").split(" ").length, "token_type", "Bearer",
                "expires_in", 299, "scope", formulaire.get("scope")));
    }

    private boolean assertionValide(Map<String, String> formulaire) {
        try {
            SignedJWT assertion = SignedJWT.parse(formulaire.get("client_assertion"));
            dernierKid = assertion.getHeader().getKeyID();
            return "client_credentials".equals(formulaire.get("grant_type"))
                    && CLIENT.equals(formulaire.get("client_id"))
                    && Arrays.stream(formulaire.get("scope").split(" ")).anyMatch(PORTEES_DE_SERVICE::contains)
                    && assertion.verify(new RSASSAVerifier(clePublique))
                    && CLIENT.equals(assertion.getJWTClaimsSet().getIssuer())
                    && CLIENT.equals(assertion.getJWTClaimsSet().getSubject())
                    && assertion.getJWTClaimsSet().getAudience().equals(List.of(EMETTEUR))
                    && assertion.getJWTClaimsSet().getJWTID() != null;
        } catch (Exception illisible) {
            return false;
        }
    }

    /** L'autorité dont le simulateur rend les jetons : sa racine est l'ancre à déclarer. */
    AutoriteDHorodatageDEssai horodatage() {
        return horodatage;
    }

    /** VS-165 : le jeton RFC 3161 de l'empreinte reçue. */
    private void horodater(HttpExchange echange) throws IOException {
        if (!accueillir(echange)) {
            return;
        }
        String sha256 = JSON.readTree(echange.getRequestBody()).path("sha256").asString();
        if (panne == Panne.SANS_SIGNATURE) {
            repondre(echange, 200, Map.of("numeroSerie", "0a"));
            return;
        }
        repondre(echange, 200, Map.of("jeton", horodatage.jeton(panne == Panne.AUTRE_EMPREINTE ? "0".repeat(64) : sha256,
                HORODATAGE), "horodatage", HORODATAGE.toString(), "numeroSerie", "0a"));
    }

    /** Faux si la réponse est déjà partie : jeton d'accès refusé, panne ou corps vide. */
    private boolean accueillir(HttpExchange echange) throws IOException {
        String autorisation = echange.getRequestHeaders().getFirst("Authorization");
        if (panne == Panne.JETON_REVOQUE || autorisation == null || !autorisation.matches("Bearer jeton-\\d+-\\d+")) {
            repondre(echange, 401, Map.of("status", 401));
            return false;
        }
        if (panne == Panne.SERVEUR_EN_PANNE) {
            repondre(echange, 503, Map.of("status", 503));
            return false;
        }
        if (panne == Panne.CORPS_VIDE) {
            echange.sendResponseHeaders(200, -1);
            echange.close();
            return false;
        }
        return true;
    }

    private void signer(HttpExchange echange) throws IOException {
        if (!accueillir(echange)) {
            return;
        }
        String sha256 = JSON.readTree(echange.getRequestBody()).path("sha256").asString();
        if (panne == Panne.SANS_SIGNATURE) {
            repondre(echange, 200, Map.of("horodatee", false));
            return;
        }
        repondre(echange, 200, Map.of("cms", Base64.getEncoder().encodeToString(("simule:" + sha256)
                .getBytes(StandardCharsets.UTF_8)), "horodatee", true));
    }

    private void verifier(HttpExchange echange) throws IOException {
        JsonNode corps = JSON.readTree(echange.getRequestBody());
        String signe = new String(Base64.getDecoder().decode(corps.path("cms").asString()), StandardCharsets.UTF_8);
        boolean integre = signe.equals("simule:" + corps.path("sha256").asString());
        if (panne == Panne.SANS_SIGNATAIRE) {
            repondre(echange, 200, Map.of("integre", integre, "signatures", List.of()));
            return;
        }
        repondre(echange, 200, Map.of("integre", integre, "niveau", "CAdES-B-T", "signatures", List.of(Map.of(
                "signataire", "CN=Cachet simulé", "valide", integre, "horodatage", "2026-11-24T19:50:45Z",
                "horodatageDeDocument", false))));
    }

    /** Le signataire signe dans la session intégrée (ce que l'iframe ferait). */
    void signer(String enveloppe) {
        // L'heure de signature est celle du moment, comme chez VinaSign : une heure figée faisait échouer le contrat
        // (signée il y a moins de dix minutes) selon l'heure à laquelle la suite tournait.
        String maintenant = Instant.now().truncatedTo(ChronoUnit.SECONDS).toString();
        enveloppes.computeIfPresent(enveloppe, (id, e) -> e.avec("terminee", "signe", maintenant));
    }

    /** Le signataire refuse dans la session intégrée. */
    void refuser(String enveloppe) {
        enveloppes.computeIfPresent(enveloppe, (id, e) -> e.avec("refusee", "refuse", null));
    }

    String derniereAttestation() {
        return derniereAttestation;
    }

    String derniereReference() {
        return derniereReference;
    }

    private void enveloppes(HttpExchange echange) throws IOException {
        String autorisation = echange.getRequestHeaders().getFirst("Authorization");
        if (panne == Panne.JETON_REVOQUE || autorisation == null || !autorisation.matches("Bearer jeton-\\d+-6")) {
            repondre(echange, 401, Map.of("status", 401));
            return;
        }
        if (panne == Panne.SERVEUR_EN_PANNE) {
            repondre(echange, 503, Map.of("status", 503));
            return;
        }
        String[] chemin = echange.getRequestURI().getPath().replaceFirst("^/api/v1/envelopes/?", "").split("/");
        String methode = echange.getRequestMethod();
        if (chemin[0].isEmpty() && "POST".equals(methode)) {
            creer(echange);
            return;
        }
        Enveloppe enveloppe = enveloppes.get(chemin[0]);
        if (enveloppe == null) {
            repondre(echange, 404, Map.of("status", 404, "detail", "Enveloppe introuvable."));
            return;
        }
        String action = chemin.length > 1 ? chemin[1] : "";
        switch (methode + " " + action) {
            case "PUT signers" -> definirLeSignataire(echange, enveloppe);
            case "POST send" -> repondre(echange, 200, vue(enveloppes.compute(enveloppe.id(),
                    (id, e) -> e.avec("envoyee", "en-attente", null))));
            case "POST sessions" -> session(echange, enveloppe);
            case "POST cancel" -> annuler(echange, enveloppe);
            default -> repondre(echange, 200, vue(enveloppe));
        }
    }

    private void creer(HttpExchange echange) throws IOException {
        JsonNode corps = JSON.readTree(echange.getRequestBody());
        dernierCorpsDEnveloppe = corps;
        derniereReference = corps.path("externalReference").asString();
        String id = java.util.UUID.randomUUID().toString();
        enveloppes.put(id, new Enveloppe(id, derniereReference, null, null, null, "brouillon", null, null));
        repondre(echange, 201, vue(enveloppes.get(id)));
    }

    private void definirLeSignataire(HttpExchange echange, Enveloppe enveloppe) throws IOException {
        JsonNode signataire = JSON.readTree(echange.getRequestBody()).path(0);
        dernierSignataire = signataire;
        if ("sur-place".equals(signataire.path("type").asString()) && !surPlaceValide(signataire)) {
            repondre(echange, 422, Map.of("status", 422, "detail", "Signataire sur place invalide (VS-ADR-010)."));
            return;
        }
        Enveloppe definie = new Enveloppe(enveloppe.id(), enveloppe.reference(), java.util.UUID.randomUUID().toString(),
                signataire.path("sujetExterne").asString(), signataire.path("niveau").asString(), enveloppe.statut(),
                "en-attente", null);
        enveloppes.put(enveloppe.id(), definie);
        repondre(echange, 200, vue(definie));
    }

    /**
     * VS-ADR-010 : un signataire sur place n'a pas de courriel, a une qualité, et un représentant légal nomme la personne
     * représentée.
     */
    private static boolean surPlaceValide(JsonNode signataire) {
        String qualite = signataire.path("qualite").asString("");
        return !signataire.has("courriel") && !qualite.isEmpty()
                && (!"representant-legal".equals(qualite) || !signataire.path("represente").asString("").isEmpty());
    }

    /** Le dernier corps de création d'enveloppe reçu. */
    JsonNode dernierCorpsDEnveloppe() {
        return dernierCorpsDEnveloppe;
    }

    /** Le dernier signataire désigné. */
    JsonNode dernierSignataire() {
        return dernierSignataire;
    }

    /** VS-044 : l'attestation est vérifiée comme VinaSign le fait — signature, émetteur, audience, sujet, seconde preuve. */
    private void session(HttpExchange echange, Enveloppe enveloppe) throws IOException {
        JsonNode corps = JSON.readTree(echange.getRequestBody());
        derniereAttestation = corps.path("attestation").asString();
        if (panne == Panne.ATTESTATION_REFUSEE || !attestationValide(derniereAttestation, enveloppe)) {
            repondre(echange, 403, Map.of("status", 403, "detail", "Niveau renforcé : une seconde preuve (amr) est exigée."));
            return;
        }
        repondre(echange, 201, Map.of("url", "https://signer.vinasign.simule/integre/" + enveloppe.id(),
                "expireLe", "2099-01-01T00:05:00Z"));
    }

    private boolean attestationValide(String attestation, Enveloppe enveloppe) {
        try {
            SignedJWT jwt = SignedJWT.parse(attestation);
            List<String> amr = jwt.getJWTClaimsSet().getStringListClaim("amr");
            return jwt.verify(new RSASSAVerifier(clePublique)) && CLIENT.equals(jwt.getJWTClaimsSet().getIssuer())
                    && jwt.getJWTClaimsSet().getAudience().equals(List.of(EMETTEUR + "/attestations"))
                    && enveloppe.sujet().equals(jwt.getJWTClaimsSet().getSubject())
                    && jwt.getJWTClaimsSet().getDateClaim("auth_time") != null
                    && (!"renforce".equals(enveloppe.niveau()) || amr.contains("otp"));
        } catch (Exception illisible) {
            return false;
        }
    }

    private void annuler(HttpExchange echange, Enveloppe enveloppe) throws IOException {
        if (!java.util.Set.of("brouillon", "envoyee").contains(enveloppe.statut())) {
            repondre(echange, 409, Map.of("status", 409, "detail", "Transition interdite."));
            return;
        }
        repondre(echange, 200, vue(enveloppes.compute(enveloppe.id(), (id, e) -> e.avec("annulee", "en-attente",
                null))));
    }

    private static Map<String, Object> vue(Enveloppe enveloppe) {
        List<Map<String, Object>> signataires = enveloppe.signataire() == null ? List.of()
                : List.of(Map.of("id", enveloppe.signataire(), "statut", enveloppe.statutDuSignataire(), "ordre", 1));
        List<Map<String, Object>> evenements = enveloppe.signeeLe() == null ? List.of()
                : List.of(Map.of("type", "signataire-a-signe", "survenuLe", enveloppe.signeeLe()));
        return Map.of("id", enveloppe.id(), "referenceExterne", enveloppe.reference(), "mode", "empreinte",
                "statut", enveloppe.statut(), "signataires", signataires, "evenements", evenements);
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
