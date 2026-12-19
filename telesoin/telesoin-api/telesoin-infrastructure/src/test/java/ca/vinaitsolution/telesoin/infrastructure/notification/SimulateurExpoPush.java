package ca.vinaitsolution.telesoin.infrastructure.notification;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;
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
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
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
 *
 * <p>Reçus (ADR-0109), au contrat public de {@code POST /--/api/v2/push/getReceipts} : {@code {"ids":[…]}} en
 * entrée (1 à 1000 tickets), {@code {"data":{ticket:{"status":"ok"}}}} en sortie; un ticket inconnu ou dont le reçu
 * n'est pas prêt est absent. Chaque ticket accepté est unique et retient son jeton : un jeton qui contient
 * « Desinstalle » est accepté à l'envoi mais son reçu dit {@code DeviceNotRegistered} — l'application a été
 * désinstallée entre-temps —, « Identifiants » reçoit {@code InvalidCredentials}; les reçus peuvent être retenus,
 * comme lorsque la passerelle ne les a pas encore préparés.
 */
public final class SimulateurExpoPush implements AutoCloseable {

    static final String CHEMIN = "/--/api/v2/push/send";
    static final String CHEMIN_DES_RECUS = "/--/api/v2/push/getReceipts";
    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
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
    private volatile boolean recusRetenus;
    private final Map<String, String> jetonsParTicket = new ConcurrentHashMap<>();
    private final AtomicLong tickets = new AtomicLong();
    private final List<JsonNode> demandesDeRecus = Collections.synchronizedList(new ArrayList<>());

    public SimulateurExpoPush() {
        try {
            serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (IOException echec) {
            throw new UncheckedIOException(echec);
        }
        serveur.createContext(CHEMIN, this::traiter);
        serveur.createContext(CHEMIN_DES_RECUS, this::traiterLesRecus);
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

    /** Les reçus ne sont pas encore prêts : la passerelle ne les rend pas, jusqu'à nouvel ordre. */
    public void retenirLesRecus(boolean retenus) {
        recusRetenus = retenus;
    }

    /** Les demandes de reçus reçues, telles quelles. */
    public List<JsonNode> demandesDeRecus() {
        return List.copyOf(demandesDeRecus);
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

    private void traiterLesRecus(HttpExchange echange) throws IOException {
        try (echange) {
            if (!"POST".equals(echange.getRequestMethod())) {
                repondre(echange, 405, erreurs("Méthode non admise."));
                return;
            }
            JsonNode corps = lire(echange);
            demandesDeRecus.add(corps);
            int statut = statutImpose;
            statutImpose = 0;
            if (statut != 0) {
                repondre(echange, statut, erreurs("Statut imposé par le scénario."));
                return;
            }
            JsonNode ids = corps.path("ids");
            if (!ids.isArray() || ids.isEmpty() || ids.size() > 1000) {
                repondre(echange, 400, erreurs("\"ids\" est un tableau de 1 à 1000 tickets."));
                return;
            }
            repondre(echange, 200, recus(ids));
        }
    }

    private String recus(JsonNode ids) {
        ObjectNode reponse = JSON.createObjectNode();
        ObjectNode data = reponse.putObject("data");
        if (recusRetenus) {
            return reponse.toString();
        }
        for (JsonNode id : ids) {
            String jeton = jetonsParTicket.get(id.asString());
            if (jeton != null) {
                data.set(id.asString(), recu(jeton));
            }
        }
        return reponse.toString();
    }

    private static ObjectNode recu(String jeton) {
        ObjectNode recu = JSON.createObjectNode();
        if (jeton.contains("Desinstalle")) {
            return erreur(recu, jeton + " is not a registered push notification recipient", "DeviceNotRegistered");
        }
        if (jeton.contains("Identifiants")) {
            return erreur(recu, "Unable to retrieve the FCM server key for the recipient's app", "InvalidCredentials");
        }
        return recu.put("status", "ok");
    }

    private static JsonNode lire(HttpExchange echange) throws IOException {
        byte[] octets = echange.getRequestBody().readAllBytes();
        try {
            return JSON.readTree(octets);
        } catch (JacksonException illisible) {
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
            if (!JETON.matcher(message.path("to").asString()).matches()) {
                return "\"to\" doit être un jeton Expo.";
            }
        }
        return null;
    }

    private String tickets(ArrayNode messages) {
        ObjectNode reponse = JSON.createObjectNode();
        ArrayNode data = reponse.putArray("data");
        for (JsonNode message : messages) {
            data.add(ticket(message.path("to").asString()));
        }
        if (reponseTronquee) {
            reponseTronquee = false;
            data.remove(data.size() - 1);
        }
        return reponse.toString();
    }

    private ObjectNode ticket(String jeton) {
        ObjectNode ticket = JSON.createObjectNode();
        if (jeton.contains("Perime")) {
            return erreur(ticket, jeton + " is not a registered push notification recipient", "DeviceNotRegistered");
        }
        if (jeton.contains("Sature")) {
            return erreur(ticket, "Too many messages sent to " + jeton, "MessageRateExceeded");
        }
        // Unique d'un simulateur à l'autre, comme les tickets de la passerelle : des essais qui partagent une base ne
        // relisent jamais le reçu d'un autre.
        String id = java.util.UUID.randomUUID().toString().toUpperCase(java.util.Locale.ROOT);
        tickets.incrementAndGet();
        jetonsParTicket.put(id, jeton);
        return ticket.put("status", "ok").put("id", id);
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
