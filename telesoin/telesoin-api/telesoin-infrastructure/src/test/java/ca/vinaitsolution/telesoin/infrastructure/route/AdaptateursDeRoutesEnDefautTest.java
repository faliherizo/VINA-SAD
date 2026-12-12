package ca.vinaitsolution.telesoin.infrastructure.route;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.route.Coordonnees;
import ca.vinaitsolution.telesoin.domain.route.MatriceDeDeplacements;
import ca.vinaitsolution.telesoin.domain.route.MoteurDeRoutesIndisponible;
import ca.vinaitsolution.telesoin.domain.route.ProblemeDeRoutes;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Les adaptateurs de routes devant un service qui refuse, répond mal ou est interrompu (ADR-0062) : chacun le dit,
 * sans inventer de matrice, de lieu ni de plan.
 */
@DisplayName("Adaptateurs de routes — refus, réponses invalides, interruption (ADR-0062)")
class AdaptateursDeRoutesEnDefautTest {

    private static final Coordonnees A = new Coordonnees(48.45, -68.52);
    private static final Coordonnees B = new Coordonnees(48.44, -68.53);
    private static final Instant HUIT = Instant.parse("2026-11-24T13:00:00Z");

    private final AtomicReference<Integer> statut = new AtomicReference<>(200);
    private final AtomicReference<String> corps = new AtomicReference<>("{}");
    private final AtomicInteger appels = new AtomicInteger();
    private final HttpServer serveur = demarrer();
    private final URI adresse = URI.create("http://127.0.0.1:" + serveur.getAddress().getPort() + "/");
    private final HttpClient client = HttpClient.newHttpClient();

    private HttpServer demarrer() {
        try {
            HttpServer lance = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            lance.createContext("/", echange -> {
                appels.incrementAndGet();
                byte[] octets = corps.get().getBytes(StandardCharsets.UTF_8);
                echange.sendResponseHeaders(statut.get(), octets.length);
                try (OutputStream sortie = echange.getResponseBody()) {
                    sortie.write(octets);
                }
            });
            lance.start();
            return lance;
        } catch (IOException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    @AfterEach
    void arreter() {
        serveur.stop(0);
        Thread.interrupted();
    }

    private void repondre(int code, String json) {
        statut.set(code);
        corps.set(json);
    }

    @Test
    @DisplayName("moteur d'itinéraires : refus, code non Ok, trajet impossible, interruption")
    void matrice() {
        MatriceOsrm osrm = new MatriceOsrm(adresse, client);
        repondre(500, "{\"code\":\"Error\"}");
        assertThatThrownBy(() -> osrm.entre(List.of(A, B))).isInstanceOf(MoteurDeRoutesIndisponible.class)
                .hasMessageContaining("refusé la matrice : Error");
        repondre(200, "{\"code\":\"InvalidQuery\"}");
        assertThatThrownBy(() -> osrm.entre(List.of(A, B))).isInstanceOf(MoteurDeRoutesIndisponible.class)
                .hasMessageContaining("InvalidQuery");
        repondre(200, "{\"code\":\"Ok\",\"durations\":[[0,null],[60,0]],\"distances\":[[0,null],[500,0]]}");
        MatriceDeDeplacements matrice = osrm.entre(List.of(A, B));
        assertThat(matrice.duree(0, 1)).isEqualTo(MatriceDeDeplacements.INACCESSIBLE);
        assertThat(matrice.distance(1, 0)).isEqualTo(500);
        Thread.currentThread().interrupt();
        assertThatThrownBy(() -> osrm.entre(List.of(A, B))).hasMessageContaining("interrompu");
        assertThat(Thread.interrupted()).isTrue();
    }

    /** US-635 (b) : OSRM refuse une table de moins de deux points; l'optimisation d'un jour sans quart tombait en 500. */
    @Test
    @DisplayName("moteur d'itinéraires : moins de deux points, la matrice triviale sans appeler le moteur")
    void matriceTriviale() {
        MatriceOsrm osrm = new MatriceOsrm(adresse, client);
        repondre(400, "{\"code\":\"InvalidQuery\"}");

        MatriceDeDeplacements unSeul = osrm.entre(List.of(A));
        MatriceDeDeplacements aucun = osrm.entre(List.of());

        assertThat(unSeul.taille()).isEqualTo(1);
        assertThat(unSeul.duree(0, 0)).isZero();
        assertThat(unSeul.distance(0, 0)).isZero();
        assertThat(aucun.taille()).isZero();
        assertThat(appels.get()).as("le moteur n'est pas appelé").isZero();
    }

    @Test
    @DisplayName("tracé : sans chemin, refus, code non Ok, réponse sans géométrie, interruption, injoignable")
    void trace() {
        TraceOsrm osrm = new TraceOsrm(adresse, client);
        repondre(400, "{\"code\":\"NoRoute\"}");
        assertThat(osrm.par(List.of(A, B))).as("le réseau ne relie pas ces points : aucun tracé").isEmpty();
        repondre(400, "{\"code\":\"NoSegment\"}");
        assertThat(osrm.par(List.of(A, B))).isEmpty();
        repondre(500, "pas du JSON");
        assertThatThrownBy(() -> osrm.par(List.of(A, B))).isInstanceOf(IllegalStateException.class)
                .isInstanceOf(MoteurDeRoutesIndisponible.class).hasMessageContaining("ne répond pas");
        repondre(500, "{}");
        assertThatThrownBy(() -> osrm.par(List.of(A, B))).hasMessageContaining("refusé le tracé : 500");
        repondre(200, "{\"code\":\"InvalidQuery\"}");
        assertThatThrownBy(() -> osrm.par(List.of(A, B))).hasMessageContaining("refusé le tracé : InvalidQuery");
        repondre(200, "{\"code\":\"Ok\",\"routes\":[]}");
        assertThatThrownBy(() -> osrm.par(List.of(A, B))).hasMessageContaining("refusé le tracé : Ok");
        repondre(200, "{\"code\":\"Ok\",\"routes\":[{\"geometry\":\"_p~iF~ps|U_ulLnnqC\"}]}");
        assertThat(osrm.par(List.of(A, B))).hasValueSatisfying(trace -> {
            assertThat(trace.polyligne()).isEqualTo("_p~iF~ps|U_ulLnnqC");
            assertThat(trace.passages()).containsExactly(A, B);
        });
        Thread.currentThread().interrupt();
        assertThatThrownBy(() -> osrm.par(List.of(A, B))).hasMessageContaining("interrompu");
        assertThat(Thread.interrupted()).isTrue();
        assertThatThrownBy(() -> new TraceOsrm(URI.create("http://127.0.0.1:1/"), client).par(List.of(A, B)))
                .isInstanceOf(MoteurDeRoutesIndisponible.class).hasMessageContaining("ne répond pas");
    }

    @Test
    @DisplayName("géocodeur : refus, réponse qui n'est pas une liste, interruption")
    void geocodeur() {
        GeocodeurNominatim nominatim = new GeocodeurNominatim(adresse, client);
        repondre(503, "[]");
        assertThatThrownBy(() -> nominatim.geocoder("1, rue A")).hasMessageContaining("statut 503");
        repondre(200, "{\"erreur\":\"x\"}");
        assertThat(nominatim.geocoder("1, rue A")).isEmpty();
        Thread.currentThread().interrupt();
        assertThatThrownBy(() -> nominatim.geocoder("1, rue A")).hasMessageContaining("interrompu");
        assertThat(Thread.interrupted()).isTrue();
    }

    private static ProblemeDeRoutes probleme(List<ProblemeDeRoutes.Ressource> ressources, Instant debutDeLArret) {
        return new ProblemeDeRoutes(LocalDate.of(2026, 11, 24), ressources, List.of(new ProblemeDeRoutes.Arret(
                UUID.randomUUID(), B, Duration.ofMinutes(30), debutDeLArret, HUIT.plusSeconds(28_800), Set.of(), 50,
                Optional.of("inf.a"))));
    }

    private static final List<ProblemeDeRoutes.Ressource> UNE = List.of(new ProblemeDeRoutes.Ressource("inf.a", A, A,
            HUIT, HUIT.plusSeconds(28_800), Set.of()));

    @Test
    @DisplayName("optimiseur : sans ressource tout reste, refus, code d'erreur, injoignable, interruption")
    void optimiseur() {
        OptimiseurVroom vroom = new OptimiseurVroom(adresse, client);
        MatriceDeDeplacements matrice = new MatriceDeDeplacements(
                new long[][] {{0, 0, MatriceDeDeplacements.INACCESSIBLE}, {0, 0, 1}, {1, 1, 0}},
                new long[][] {{0, 0, 1}, {0, 0, 1}, {1, 1, 0}});
        ProblemeDeRoutes sansRessource = new ProblemeDeRoutes(LocalDate.of(2026, 11, 24), List.of(),
                List.of(new ProblemeDeRoutes.Arret(UUID.randomUUID(), B, Duration.ofMinutes(30), HUIT,
                        HUIT.plusSeconds(3600), Set.of(), 50, Optional.empty())));
        assertThat(vroom.optimiser(sansRessource, matrice).nonAffectees()).hasSize(1);
        ProblemeDeRoutes tot = probleme(UNE, HUIT.minusSeconds(3600));
        repondre(500, "{\"code\":3,\"error\":\"Invalid matrix\"}");
        assertThatThrownBy(() -> vroom.optimiser(tot, matrice)).isInstanceOf(MoteurDeRoutesIndisponible.class)
                .hasMessageContaining("Invalid matrix");
        repondre(200, "{\"code\":2,\"error\":\"Internal\"}");
        assertThatThrownBy(() -> vroom.optimiser(probleme(UNE, HUIT), matrice))
                .isInstanceOf(MoteurDeRoutesIndisponible.class).hasMessageContaining("Internal");
        repondre(200, "{\"code\":0,\"routes\":[],\"unassigned\":[]}");
        assertThat(vroom.optimiser(probleme(UNE, HUIT), matrice).routes()).isEmpty();
        Thread.currentThread().interrupt();
        assertThatThrownBy(() -> vroom.optimiser(probleme(UNE, HUIT), matrice)).hasMessageContaining("interrompue");
        assertThat(Thread.interrupted()).isTrue();
        assertThatThrownBy(() -> new OptimiseurVroom(URI.create("http://127.0.0.1:1/"), client)
                .optimiser(probleme(UNE, HUIT), matrice)).isInstanceOf(MoteurDeRoutesIndisponible.class)
                .hasMessageContaining("ne répond pas");
    }
}
