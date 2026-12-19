package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.planification.PlanifierLesRoutes;
import ca.vinaitsolution.telesoin.application.planification.ReconstituerLesTraces;
import ca.vinaitsolution.telesoin.domain.route.Geocodeur;
import ca.vinaitsolution.telesoin.domain.route.MatriceDeDeplacements;
import ca.vinaitsolution.telesoin.domain.route.MoteurDeRoutesIndisponible;
import ca.vinaitsolution.telesoin.domain.route.PlanDeRoutes;
import ca.vinaitsolution.telesoin.domain.route.TraceDeRoute;
import ca.vinaitsolution.telesoin.infrastructure.route.GeocodeurNominatim;
import ca.vinaitsolution.telesoin.infrastructure.route.MatriceOsrm;
import ca.vinaitsolution.telesoin.infrastructure.route.OptimiseurVroom;
import ca.vinaitsolution.telesoin.infrastructure.route.TraceOsrm;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.stream.Stream;

/**
 * Moteurs des routes (critère 6.1, ADR-0062) : géocodeur (format Nominatim), moteur d'itinéraires (OSRM : matrice et
 * tracés, ADR-0104) et
 * optimiseur (VROOM), chacun à son adresse. Sans adresse, le moteur se dit indisponible au premier usage plutôt que
 * d'inventer un lieu, un trajet ou une route; le service cartographique hébergé au Canada reste à fixer.
 *
 * <p>Les moteurs auto-hébergés sont des services internes : joints en TLS par leur relais (Devis 16.9, ADR-0277), ils
 * ne font confiance qu'à l'autorité interne quand {@code telesoin.routes.autorite} la désigne. Sans autorité, le client
 * garde le magasin de la JVM : celui d'un service hébergé ailleurs, sous certificat public.
 */
public final class ConfigurationDesRoutes {

    static final String INDISPONIBLE = "Le moteur de routes « %s » n'est pas configuré (telesoin.routes.%s) : la "
            + "planification des routes est indisponible.";

    private ConfigurationDesRoutes() {
    }

    /**
     * Les moteurs, construits ici et non en bean : un enregistrement de la couche application ne se prête pas au
     * mandataire des aspects (voir ConfigurationPlanification).
     */
    static PlanifierLesRoutes.Moteurs moteurs(Adresses adresses, String autorite) {
        HttpClient client = client(autorite);
        String geocodeur = adresses.geocodeur();
        String itineraires = adresses.itineraires();
        String optimiseur = adresses.optimiseur();
        return new PlanifierLesRoutes.Moteurs(geocodeur(geocodeur, client), itineraires(itineraires, client),
                optimiseur(optimiseur, client), traces(itineraires, client));
    }

    static Geocodeur geocodeur(String adresse, HttpClient client) {
        if (adresse == null || adresse.isBlank()) {
            return lieu -> {
                throw new MoteurDeRoutesIndisponible(INDISPONIBLE.formatted("géocodeur", "geocodeur"));
            };
        }
        return new GeocodeurNominatim(URI.create(adresse), client);
    }

    static MatriceDeDeplacements.Calcul itineraires(String adresse, HttpClient client) {
        if (adresse == null || adresse.isBlank()) {
            return points -> {
                throw new MoteurDeRoutesIndisponible(INDISPONIBLE.formatted("itinéraires", "itineraires"));
            };
        }
        return new MatriceOsrm(URI.create(adresse), client);
    }

    /** Les tracés (ADR-0104) : le même moteur d'itinéraires, à la même adresse, que la matrice. */
    static TraceDeRoute.Calcul traces(String adresse, HttpClient client) {
        if (adresse == null || adresse.isBlank()) {
            return passages -> {
                throw new MoteurDeRoutesIndisponible(INDISPONIBLE.formatted("itinéraires", "itineraires"));
            };
        }
        return new TraceOsrm(URI.create(adresse), client);
    }

    /**
     * Le service d'itinéraires de la reprise des tracés (ADR-0144) : absent sans adresse — la reprise ne fait alors
     * rien et le dit, au lieu d'échouer.
     */
    static ReconstituerLesTraces.ServiceDItineraires serviceDesTraces(String adresse, String autorite) {
        if (adresse == null || adresse.isBlank()) {
            return ReconstituerLesTraces.ServiceDItineraires.absent();
        }
        return ReconstituerLesTraces.ServiceDItineraires.de(traces(adresse, client(autorite)));
    }

    /** Le client HTTP des moteurs : limité à l'autorité interne si elle est désignée, TLS 1.2 au plus bas. */
    static HttpClient client(String autorite) {
        if (ServicesInternesEnTls.estVide(autorite)) {
            return HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        }
        return ServicesInternesEnTls.client(autorite.strip());
    }

    static PlanDeRoutes.Optimiseur optimiseur(String adresse, HttpClient client) {
        if (adresse == null || adresse.isBlank()) {
            return (probleme, matrice) -> {
                throw new MoteurDeRoutesIndisponible(INDISPONIBLE.formatted("optimiseur", "optimiseur"));
            };
        }
        return new OptimiseurVroom(URI.create(adresse), client);
    }

    /**
     * Les adresses des trois moteurs, telles que la garde des liens internes les examine (ADR-0131, ADR-0277) : un
     * moteur sans adresse n'est pas un lien; un moteur joint autrement qu'en {@code https} est un lien en clair.
     */
    public record Adresses(String geocodeur, String itineraires, String optimiseur) {

        private Stream<String> utilisees() {
            return Stream.of(geocodeur, itineraires, optimiseur).filter(a -> !ServicesInternesEnTls.estVide(a));
        }

        public boolean estUtilise() {
            return utilisees().findAny().isPresent();
        }

        public boolean estChiffre() {
            return utilisees().allMatch(a -> a.strip().startsWith("https://"));
        }
    }
}
