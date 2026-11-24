package ca.vinaitsolution.telesoin.infrastructure.notification;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Simulateur de la passerelle Expo Push (bac à sable des notifications mobiles, ADR-0095), fidèle au contrat public
 * de {@code POST /--/api/v2/push/send} : un tableau de messages en entrée, {@code {"data":[…]}} en sortie, un ticket
 * par message dans le même ordre — {@code {"status":"ok","id":…}}, ou {@code {"status":"error","message":…,
 * "details":{"error":"DeviceNotRegistered"}}}. Une requête mal formée reçoit 400 et {@code {"errors":[…]}}.
 *
 * <p>Le scénario règle la passerelle : un jeton qui contient « Perime » est inconnu ({@code DeviceNotRegistered}),
 * « Sature » dépasse son débit ({@code MessageRateExceeded}); un statut imposé (429, 500…) répond à la requête
 * suivante; une réponse tronquée omet le dernier ticket. Chaque requête reçue est retenue — pour prouver ce qui
 * quitte la plateforme.
 */
public final class SimulateurExpoPush implements AutoCloseable {

    static final String CHEMIN = "/--/api/v2/push/send";
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Pattern JETON = Pattern.compile("^Expo(nent)?PushToken\\[[^\\]]+]$");

    /** Une requête reçue : son corps et ses en-têtes. */
    public record Requete(JsonNode corps, Map<String, List<String>> entetes) {

        public String entete(String nom) {
            return entetes.entrySet().stream().filter(entree -> entree.getKey().equalsIgnoreCase(nom))
                    .map(entree -> entree.getValue().getFirst()).findFirst().orElse(null);
        }
    }

    private final HttpServer serveur;
    private final List<Requete> requetes = Collections.synchronizedList(new ArrayList<>());
    private volatile int statutImpose;
    private volatile boolean reponseTronquee;
    private volatile boolean reponseIllisible;

    public SimulateurExpoPush() {
        try {
            serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (IOException echec) {
            throw new UncheckedIOException(echec);
        }
        serveur.createContext(CHEMIN, this::traiter);
        serveur.start();
    }

    public URI adresse() {
        return URI.create("http://127.0.0.1:" + serveur.getAddress().getPort());
    }

    public List<Requete> requetes() {
        return List.copyOf(requetes);
    }

    /** La prochaine requête reçoit ce statut, sans ticket. */
    public void imposerLeStatut(int statut) {
        statutImpose = statut;
    }

    /** La prochaine réponse omet le dernier ticket. */
    public void tronquerLaReponse() {
        reponseTronquee = true;
    }

    /** La prochaine réponse n'est pas du JSON. */
    public void rendreLaReponseIllisible() {
        reponseIllisible = true;
    }

    private void traiter(HttpExchange echange) throws IOException {
        try (echange) {
            if (!"POST".equals(echange.getRequestMethod())) {
                repondre(echange, 405, erreurs("Méthode non admise."));
                return;
            }
            JsonNode corps = lire(echange);
            requetes.add(new Requete(corps, Map.copyOf(echange.getRequestHeaders())));
            int statut = statutImpose;
            statutImpose = 0;
            if (statut != 0) {
                repondre(echange, statut, erreurs("Statut imposé par le scénario."));
                return;
            }
            String invalide = invalide(echange, corps);
            if (invalide != null) {
                repondre(echange, 400, erreurs(invalide));
                return;
            }
            if (reponseIllisible) {
                reponseIllisible = false;
                repondre(echange, 200, "<html>passerelle</html>");
                return;
            }
            repondre(echange, 200, tickets((ArrayNode) corps));
        }
    }

    private static JsonNode lire(HttpExchange echange) throws IOException {
        byte[] octets = echange.getRequestBody().readAllBytes();
        try {
            return JSON.readTree(octets);
        } catch (IOException illisible) {
            return JSON.nullNode();
        }
    }

    /** Ce que la passerelle refuse : en-tête, forme du lot, et champs obligatoires de chaque message. */
    private static String invalide(HttpExchange echange, JsonNode corps) {
        String type = echange.getRequestHeaders().getFirst("Content-Type");
        if (type == null || !type.startsWith("application/json")) {
            return "Content-Type doit être application/json.";
        }
        if (!corps.isArray() || corps.isEmpty() || corps.size() > 100) {
            return "Le corps est un tableau de 1 à 100 messages.";
        }
        for (JsonNode message : corps) {
            if (!JETON.matcher(message.path("to").asText()).matches()) {
                return "\"to\" doit être un jeton Expo.";
            }
        }
        return null;
    }

    private String tickets(ArrayNode messages) {
        ObjectNode reponse = JSON.createObjectNode();
        ArrayNode data = reponse.putArray("data");
        int rang = 0;
        for (JsonNode message : messages) {
            data.add(ticket(message.path("to").asText(), rang++));
        }
        if (reponseTronquee) {
            reponseTronquee = false;
            data.remove(data.size() - 1);
        }
        return reponse.toString();
    }

    private static ObjectNode ticket(String jeton, int rang) {
        ObjectNode ticket = JSON.createObjectNode();
        if (jeton.contains("Perime")) {
            return erreur(ticket, jeton + " is not a registered push notification recipient", "DeviceNotRegistered");
        }
        if (jeton.contains("Sature")) {
            return erreur(ticket, "Too many messages sent to " + jeton, "MessageRateExceeded");
        }
        return ticket.put("status", "ok").put("id", "XXXXXXXX-XXXX-XXXX-XXXX-%012d".formatted(rang));
    }

    private static ObjectNode erreur(ObjectNode ticket, String message, String erreur) {
        ticket.put("status", "error").put("message", message).putObject("details").put("error", erreur);
        return ticket;
    }

    private static String erreurs(String message) {
        ObjectNode reponse = JSON.createObjectNode();
        reponse.putArray("errors").addObject().put("code", "VALIDATION_ERROR").put("message", message);
        return reponse.toString();
    }

    private static void repondre(HttpExchange echange, int statut, String corps) throws IOException {
        byte[] octets = corps.getBytes(StandardCharsets.UTF_8);
        echange.getResponseHeaders().add("Content-Type", "application/json");
        echange.sendResponseHeaders(statut, octets.length);
        echange.getResponseBody().write(octets);
    }

    @Override
    public void close() {
        serveur.stop(0);
    }
}
