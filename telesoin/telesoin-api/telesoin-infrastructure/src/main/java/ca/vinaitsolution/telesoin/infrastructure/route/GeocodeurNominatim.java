package ca.vinaitsolution.telesoin.infrastructure.route;

import ca.vinaitsolution.telesoin.domain.route.Coordonnees;
import ca.vinaitsolution.telesoin.domain.route.Geocodeur;
import ca.vinaitsolution.telesoin.domain.route.MoteurDeRoutesIndisponible;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;

/**
 * Géocodeur au format de Nominatim (OpenStreetMap; critère 6.1, ADR-0062) : seule l'adresse du lieu lui est
 * transmise, limitée au Canada; le client s'identifie d'un nom générique, jamais d'un renseignement personnel.
 * Éprouvé contre un simulateur au même format (bac à sable); l'instance hébergée au Canada reste à fixer.
 */
public class GeocodeurNominatim implements Geocodeur {

    static final String CLIENT = "telesoin-geocodage/1.0";
    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final Duration DELAI = Duration.ofSeconds(10);

    private final URI adresse;
    private final HttpClient client;

    public GeocodeurNominatim(URI adresse, HttpClient client) {
        this.adresse = adresse;
        this.client = client;
    }

    @Override
    public Optional<Coordonnees> geocoder(String lieu) {
        URI requete = adresse.resolve("/search?format=jsonv2&limit=1&countrycodes=ca&q="
                + URLEncoder.encode(lieu, StandardCharsets.UTF_8));
        try {
            HttpResponse<String> reponse = client.send(HttpRequest.newBuilder(requete).timeout(DELAI)
                    .header("User-Agent", CLIENT).GET().build(), HttpResponse.BodyHandlers.ofString());
            if (reponse.statusCode() != 200) {
                throw new IllegalStateException("Le géocodeur a refusé la requête (statut " + reponse.statusCode() + ").");
            }
            JsonNode resultats = JSON.readTree(reponse.body());
            if (!resultats.isArray() || resultats.isEmpty()) {
                return Optional.empty();
            }
            JsonNode premier = resultats.get(0);
            return Optional.of(new Coordonnees(Double.parseDouble(premier.get("lat").asString()),
                    Double.parseDouble(premier.get("lon").asString())));
        } catch (IOException | JacksonException echec) {
            throw new MoteurDeRoutesIndisponible("Le géocodeur ne répond pas.", echec);
        } catch (InterruptedException interrompu) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Géocodage interrompu.", interrompu);
        }
    }
}
