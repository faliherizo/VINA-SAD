package ca.vinaitsolution.telesoin.infrastructure.route;

import ca.vinaitsolution.telesoin.domain.route.Coordonnees;
import ca.vinaitsolution.telesoin.domain.route.MoteurDeRoutesIndisponible;
import ca.vinaitsolution.telesoin.domain.route.TraceDeRoute;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Tracé d'une route par le moteur d'itinéraires OSRM (service « route », profil voiture; critères 6.3, 6.4, 6.6;
 * ADR-0104) : la géométrie complète en polyligne encodée de précision 5, sans les instructions de conduite. Seules des
 * coordonnées lui sont transmises. Éprouvé contre OSRM en conteneur sur le réseau routier de Rimouski.
 */
public class TraceOsrm implements TraceDeRoute.Calcul {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final Duration DELAI = Duration.ofSeconds(30);
    /** Les points que le réseau ne relie pas : la route reste sans tracé, la carte la reliera en segments. */
    private static final Set<String> SANS_CHEMIN = Set.of("NoRoute", "NoSegment");

    private final URI adresse;
    private final HttpClient client;

    public TraceOsrm(URI adresse, HttpClient client) {
        this.adresse = adresse;
        this.client = client;
    }

    @Override
    public Optional<TraceDeRoute> par(List<Coordonnees> passages) {
        TraceDeRoute.exigerDesPassages(passages);
        String chemin = passages.stream().map(point -> String.format(Locale.ROOT, "%.6f,%.6f", point.longitude(),
                point.latitude())).collect(Collectors.joining(";"));
        HttpRequest requete = HttpRequest.newBuilder(adresse.resolve("/route/v1/driving/" + chemin
                + "?overview=full&geometries=polyline&steps=false")).timeout(DELAI).GET().build();
        try {
            HttpResponse<String> reponse = client.send(requete, HttpResponse.BodyHandlers.ofString());
            JsonNode corps = JSON.readTree(reponse.body());
            String code = corps.path("code").asString(String.valueOf(reponse.statusCode()));
            if (SANS_CHEMIN.contains(code)) {
                return Optional.empty();
            }
            JsonNode geometrie = corps.path("routes").path(0).path("geometry");
            if (reponse.statusCode() != 200 || !"Ok".equals(code) || !geometrie.isTextual()) {
                throw new IllegalStateException("Le moteur d'itinéraires a refusé le tracé : " + code);
            }
            return Optional.of(new TraceDeRoute(geometrie.asString(), passages));
        } catch (IOException | JacksonException echec) {
            throw new MoteurDeRoutesIndisponible("Le moteur d'itinéraires ne répond pas.", echec);
        } catch (InterruptedException interrompu) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Calcul du tracé interrompu.", interrompu);
        }
    }
}
