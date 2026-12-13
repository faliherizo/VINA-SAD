package ca.vinaitsolution.telesoin.infrastructure.sonnerie;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Un simulateur local d'une voie de sonnerie (APNs, FCM, jetons Google) : consigne chaque requête reçue et répond, par
 * préfixe de chemin, la suite de réponses scriptée — puis la dernière, indéfiniment. Aucun service externe n'est joint.
 */
final class SimulateurDeVoie implements AutoCloseable {

    record Requete(String methode, String chemin, Map<String, List<String>> entetes, String corps) {

        String entete(String nom) {
            return entetes.entrySet().stream().filter(entree -> entree.getKey().equalsIgnoreCase(nom))
                    .map(entree -> entree.getValue().get(0)).findFirst().orElse(null);
        }
    }

    record Reponse(int statut, String corps) {
    }

    private final HttpServer serveur;
    final List<Requete> recues = new CopyOnWriteArrayList<>();
    private final Map<String, java.util.function.Function<Requete, Reponse>> scripts =
            new java.util.concurrent.ConcurrentHashMap<>();

    SimulateurDeVoie() {
        try {
            serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (IOException echec) {
            throw new UncheckedIOException(echec);
        }
        serveur.createContext("/", echange -> {
            String corps = new String(echange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            String chemin = echange.getRequestURI().getPath();
            Requete requete = new Requete(echange.getRequestMethod(), chemin, Map.copyOf(echange.getRequestHeaders()),
                    corps);
            recues.add(requete);
            Reponse reponse = reponsePour(requete);
            byte[] octets = reponse.corps().getBytes(StandardCharsets.UTF_8);
            echange.getResponseHeaders().add("Content-Type", "application/json");
            echange.sendResponseHeaders(reponse.statut(), octets.length == 0 ? -1 : octets.length);
            if (octets.length > 0) {
                echange.getResponseBody().write(octets);
            }
            echange.close();
        });
        serveur.start();
    }

    /** Les réponses à servir, dans l'ordre, aux chemins qui commencent par ce préfixe. */
    SimulateurDeVoie repondre(String prefixe, Reponse... reponses) {
        Deque<Reponse> file = new ArrayDeque<>(List.of(reponses));
        return repondreSelon(prefixe, requete -> file.size() > 1 ? file.removeFirst() : file.getFirst());
    }

    /** La réponse, décidée d'après la requête reçue. */
    SimulateurDeVoie repondreSelon(String prefixe, java.util.function.Function<Requete, Reponse> decision) {
        scripts.put(prefixe, decision);
        return this;
    }

    private Reponse reponsePour(Requete requete) {
        return scripts.entrySet().stream().filter(script -> requete.chemin().startsWith(script.getKey()))
                .map(Map.Entry::getValue).findFirst()
                .map(decision -> decision.apply(requete))
                .orElse(new Reponse(404, ""));
    }

    List<Requete> vers(String prefixe) {
        return recues.stream().filter(requete -> requete.chemin().startsWith(prefixe)).toList();
    }

    URI adresse() {
        return URI.create("http://127.0.0.1:" + serveur.getAddress().getPort());
    }

    @Override
    public void close() {
        serveur.stop(0);
    }
}
