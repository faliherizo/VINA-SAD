package ca.vinaitsolution.telesoin.infrastructure.route;

import ca.vinaitsolution.telesoin.domain.route.Coordonnees;
import ca.vinaitsolution.telesoin.domain.route.MatriceDeDeplacements;
import ca.vinaitsolution.telesoin.domain.route.MoteurDeRoutesIndisponible;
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
import java.util.stream.Collectors;

/**
 * Matrice de déplacements par le moteur d'itinéraires OSRM (service « table », profil voiture; critère 6.1,
 * ADR-0062). Seules des coordonnées lui sont transmises. Éprouvé contre OSRM en conteneur sur un extrait
 * OpenStreetMap du Bas-Saint-Laurent (bac à sable); l'instance hébergée au Canada reste à fixer.
 */
public class MatriceOsrm implements MatriceDeDeplacements.Calcul {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final Duration DELAI = Duration.ofSeconds(30);

    private final URI adresse;
    private final HttpClient client;

    public MatriceOsrm(URI adresse, HttpClient client) {
        this.adresse = adresse;
        this.client = client;
    }

    /**
     * Moins de deux points — un jour sans quart, où aucune ressource n'ouvre de route (US-635) — : la matrice est
     * triviale, et OSRM refuse une table si courte (« InvalidQuery », « InvalidOptions »). Elle se calcule ici.
     */
    @Override
    public MatriceDeDeplacements entre(List<Coordonnees> points) {
        if (points.size() < 2) {
            long[][] nulle = new long[points.size()][points.size()];
            return new MatriceDeDeplacements(nulle, nulle);
        }
        String chemin = points.stream().map(point -> String.format(Locale.ROOT, "%.6f,%.6f", point.longitude(),
                point.latitude())).collect(Collectors.joining(";"));
        HttpRequest requete = HttpRequest.newBuilder(adresse.resolve("/table/v1/driving/" + chemin
                + "?annotations=duration,distance")).timeout(DELAI).GET().build();
        try {
            HttpResponse<String> reponse = client.send(requete, HttpResponse.BodyHandlers.ofString());
            JsonNode corps = JSON.readTree(reponse.body());
            if (reponse.statusCode() != 200 || !"Ok".equals(corps.path("code").asString())) {
                // Un refus du moteur n'est pas la faute du répartiteur : l'écran dit que la planification automatique
                // manque et que la main reste ouverte (503); le code du moteur va au journal (US-635).
                throw new MoteurDeRoutesIndisponible("Le moteur d'itinéraires a refusé la matrice : "
                        + corps.path("code").asString(String.valueOf(reponse.statusCode())));
            }
            return new MatriceDeDeplacements(lire(corps.get("durations")), lire(corps.get("distances")));
        } catch (IOException | JacksonException echec) {
            throw new MoteurDeRoutesIndisponible("Le moteur d'itinéraires ne répond pas.", echec);
        } catch (InterruptedException interrompu) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Calcul de la matrice interrompu.", interrompu);
        }
    }

    private static long[][] lire(JsonNode tableau) {
        long[][] valeurs = new long[tableau.size()][];
        for (int ligne = 0; ligne < tableau.size(); ligne++) {
            JsonNode colonnes = tableau.get(ligne);
            valeurs[ligne] = new long[colonnes.size()];
            for (int colonne = 0; colonne < colonnes.size(); colonne++) {
                JsonNode valeur = colonnes.get(colonne);
                valeurs[ligne][colonne] = valeur.isNull() ? MatriceDeDeplacements.INACCESSIBLE
                        : Math.round(valeur.asDouble());
            }
        }
        return valeurs;
    }
}
