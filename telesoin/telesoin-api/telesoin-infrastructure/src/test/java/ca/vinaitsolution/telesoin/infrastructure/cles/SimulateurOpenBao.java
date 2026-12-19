package ca.vinaitsolution.telesoin.infrastructure.cles;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Le dialogue HTTP d'OpenBao (AppRole et moteur {@code transit}), simulé en mémoire pour les essais unitaires de
 * l'adaptateur : connexion, clés, versions, chiffrement réversible et destruction. Il ne prétend pas être OpenBao — le
 * contrat du port est rejoué contre le vrai coffre par {@code ServiceDeClesSurOpenBaoTest} — mais il permet d'éprouver
 * chaque chemin d'erreur que le vrai coffre ne produit pas à la demande.
 */
final class SimulateurOpenBao implements AutoCloseable {

    static final String ROLE = "role-essai";
    static final String SECRET = "secret-essai";
    private static final Pattern CHEMIN = Pattern.compile("/v1/transit/(keys|encrypt|decrypt)/([^/]+)(/rotate|/config)?");
    private static final Pattern CHIFFRE = Pattern.compile("vault:v(\\d+):(.*)");

    private final HttpServer serveur;
    private final ObjectMapper json = JsonMapper.builderWithJackson2Defaults().build();
    private final Map<String, Integer> versions = new ConcurrentHashMap<>();
    private final Map<String, Boolean> suppressionPermise = new ConcurrentHashMap<>();
    private final AtomicInteger connexions = new AtomicInteger();
    private final List<String> requetes = new ArrayList<>();
    /** Réponse imposée à une requête qui commence par ce préfixe (« POST /v1/transit/encrypt »). */
    private final Map<String, Panne> pannes = new ConcurrentHashMap<>();
    private volatile String jetonValide = "jeton-1";
    private volatile long dureeDuJeton = 3600;

    SimulateurOpenBao() throws IOException {
        serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        serveur.createContext("/", this::traiter);
        serveur.start();
    }

    URI adresse() {
        return URI.create("http://127.0.0.1:" + serveur.getAddress().getPort());
    }

    int connexions() {
        return connexions.get();
    }

    synchronized List<String> requetes() {
        return List.copyOf(requetes);
    }

    /** Le prochain appel dont la ligne commence ainsi reçoit ce statut et ce corps. */
    void panne(String ligne, int statut, String corps) {
        panneApres(ligne, 0, statut, corps);
    }

    /** Comme {@link #panne}, après avoir laissé passer normalement {@code ignorees} appels semblables. */
    void panneApres(String ligne, int ignorees, int statut, String corps) {
        pannes.put(ligne, new Panne(new AtomicInteger(ignorees), statut, corps));
    }

    private record Panne(AtomicInteger ignorees, int statut, String corps) {
    }

    /** Le jeton en cours n'est plus admis : le coffre répondra 403 jusqu'à une nouvelle connexion. */
    void revoquerLeJeton() {
        jetonValide = "jeton-" + (connexions.get() + 1000);
    }

    void dureeDuJeton(long secondes) {
        dureeDuJeton = secondes;
    }

    @Override
    public void close() {
        serveur.stop(0);
    }

    private void traiter(HttpExchange echange) throws IOException {
        String ligne = echange.getRequestMethod() + " " + echange.getRequestURI().getPath();
        synchronized (this) {
            requetes.add(ligne + " " + echange.getRequestHeaders().getFirst("X-Vault-Token"));
        }
        JsonNode corps = lireLeCorps(echange);
        for (Map.Entry<String, Panne> panne : pannes.entrySet()) {
            if (ligne.startsWith(panne.getKey()) && panne.getValue().ignorees().getAndDecrement() <= 0) {
                pannes.remove(panne.getKey());
                repondre(echange, panne.getValue().statut(), panne.getValue().corps());
                return;
            }
        }
        if (ligne.equals("POST /v1/auth/approle/login")) {
            seConnecter(echange, corps);
            return;
        }
        if (!jetonValide.equals(echange.getRequestHeaders().getFirst("X-Vault-Token"))) {
            repondre(echange, 403, "{\"errors\":[\"permission denied\"]}");
            return;
        }
        Matcher chemin = CHEMIN.matcher(echange.getRequestURI().getPath());
        if (!chemin.matches()) {
            repondre(echange, 404, "");
            return;
        }
        transit(echange, chemin.group(1), chemin.group(2), chemin.group(3), corps);
    }

    private void seConnecter(HttpExchange echange, JsonNode corps) throws IOException {
        if (!ROLE.equals(corps.path("role_id").asString()) || !SECRET.equals(corps.path("secret_id").asString())) {
            repondre(echange, 400, "{\"errors\":[\"invalid role or secret ID\"]}");
            return;
        }
        jetonValide = "jeton-" + connexions.incrementAndGet();
        repondre(echange, 200, "{\"auth\":{\"client_token\":\"" + jetonValide + "\",\"lease_duration\":"
                + dureeDuJeton + "}}");
    }

    private void transit(HttpExchange echange, String operation, String nom, String suite, JsonNode corps)
            throws IOException {
        String methode = echange.getRequestMethod();
        Integer derniere = versions.get(nom);
        switch (operation + (suite == null ? "" : suite) + " " + methode) {
            case "keys GET" -> repondre(echange, derniere == null ? 404 : 200, derniere == null ? ""
                    : "{\"data\":{\"latest_version\":" + derniere + ",\"type\":\"aes256-gcm96\"}}");
            case "keys POST" -> {
                versions.putIfAbsent(nom, 1);
                repondre(echange, 204, "");
            }
            case "keys/rotate POST" -> {
                versions.computeIfPresent(nom, (cle, version) -> version + 1);
                repondre(echange, derniere == null ? 400 : 200, "");
            }
            case "keys/config POST" -> {
                suppressionPermise.put(nom, corps.path("deletion_allowed").asBoolean());
                repondre(echange, derniere == null ? 400 : 204, "");
            }
            case "keys DELETE" -> supprimer(echange, nom);
            case "encrypt POST" -> chiffrer(echange, nom, derniere, corps);
            case "decrypt POST" -> dechiffrer(echange, nom, derniere, corps);
            default -> repondre(echange, 405, "");
        }
    }

    private void supprimer(HttpExchange echange, String nom) throws IOException {
        if (!Boolean.TRUE.equals(suppressionPermise.get(nom))) {
            repondre(echange, 400, "{\"errors\":[\"deletion is not allowed for this key\"]}");
            return;
        }
        versions.remove(nom);
        repondre(echange, 204, "");
    }

    private void chiffrer(HttpExchange echange, String nom, Integer derniere, JsonNode corps) throws IOException {
        if (derniere == null) {
            repondre(echange, 400, "{\"errors\":[\"encryption key not found\"]}");
            return;
        }
        String clair = corps.path("plaintext").asString();
        String chiffre = Base64.getEncoder().encodeToString((nom + "|" + clair).getBytes(StandardCharsets.UTF_8));
        repondre(echange, 200, "{\"data\":{\"ciphertext\":\"vault:v" + derniere + ":" + chiffre + "\"}}");
    }

    private void dechiffrer(HttpExchange echange, String nom, Integer derniere, JsonNode corps) throws IOException {
        Matcher chiffre = CHIFFRE.matcher(corps.path("ciphertext").asString());
        if (derniere == null || !chiffre.matches() || Integer.parseInt(chiffre.group(1)) > derniere) {
            repondre(echange, 400, "{\"errors\":[\"encryption key not found\"]}");
            return;
        }
        String[] parties = new String(Base64.getDecoder().decode(chiffre.group(2)), StandardCharsets.UTF_8)
                .split("\\|", 2);
        if (!parties[0].equals(nom)) {
            repondre(echange, 400, "{\"errors\":[\"cipher: message authentication failed\"]}");
            return;
        }
        repondre(echange, 200, "{\"data\":{\"plaintext\":\"" + parties[1] + "\"}}");
    }

    private JsonNode lireLeCorps(HttpExchange echange) throws IOException {
        byte[] octets = echange.getRequestBody().readAllBytes();
        return octets.length == 0 ? json.createObjectNode() : json.readTree(octets);
    }

    private static void repondre(HttpExchange echange, int statut, String corps) throws IOException {
        byte[] octets = corps.getBytes(StandardCharsets.UTF_8);
        echange.sendResponseHeaders(statut, octets.length == 0 ? -1 : octets.length);
        if (octets.length > 0) {
            echange.getResponseBody().write(octets);
        }
        echange.close();
    }
}
