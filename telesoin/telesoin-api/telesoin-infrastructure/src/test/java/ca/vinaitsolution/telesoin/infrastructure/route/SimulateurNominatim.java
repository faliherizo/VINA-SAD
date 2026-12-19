package ca.vinaitsolution.telesoin.infrastructure.route;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Simulateur du service « search » de Nominatim (bac à sable du géocodage, ADR-0062) : il répond au même format
 * JSON, à partir d'un fichier de données (lieux publics de Rimouski), et retient chaque requête reçue — pour prouver
 * que seule l'adresse quitte la plateforme.
 */
public final class SimulateurNominatim implements AutoCloseable {

    private final HttpServer serveur;
    private final Map<String, JsonNode> adresses = new HashMap<>();
    private final List<String> requetes = new ArrayList<>();
    private final List<String> clients = new ArrayList<>();

    public SimulateurNominatim(String donnees) {
        try (InputStream lu = SimulateurNominatim.class.getResourceAsStream(donnees)) {
            JsonMapper.builderWithJackson2Defaults().build().readTree(lu).get("adresses").forEach(adresse ->
                    adresses.put(adresse.get("adresse").asString(), adresse));
            serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (IOException echec) {
            throw new UncheckedIOException(echec);
        }
        serveur.createContext("/search", echange -> {
            String requete = echange.getRequestURI().getRawQuery();
            requetes.add(requete);
            clients.add(echange.getRequestHeaders().getFirst("User-Agent"));
            String adresse = "";
            for (String parametre : requete.split("&")) {
                if (parametre.startsWith("q=")) {
                    adresse = URLDecoder.decode(parametre.substring(2), StandardCharsets.UTF_8)
                            .toLowerCase(Locale.CANADA_FRENCH).strip();
                }
            }
            JsonNode trouvee = adresses.get(adresse);
            byte[] corps = (trouvee == null ? "[]" : "[{\"lat\":\"" + trouvee.get("lat").asString() + "\",\"lon\":\""
                    + trouvee.get("lon").asString() + "\"}]").getBytes(StandardCharsets.UTF_8);
            echange.getResponseHeaders().add("Content-Type", "application/json");
            echange.sendResponseHeaders(200, corps.length);
            echange.getResponseBody().write(corps);
            echange.close();
        });
        serveur.start();
    }

    public URI adresse() {
        return URI.create("http://127.0.0.1:" + serveur.getAddress().getPort());
    }

    public List<String> requetes() {
        return List.copyOf(requetes);
    }

    public List<String> clients() {
        return List.copyOf(clients);
    }

    @Override
    public void close() {
        serveur.stop(0);
    }
}
