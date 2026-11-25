package ca.vinaitsolution.telesoin.domain.route;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Le tracé d'une route et sa polyligne encodée (critères 6.3, 6.4, 6.6; ADR-0104). */
@DisplayName("Tracé d'une route (ADR-0104)")
class TraceDeRouteTest {

    private static final Coordonnees CLSC = new Coordonnees(48.4489, -68.5230);
    private static final Coordonnees NAZARETH = new Coordonnees(48.43, -68.54);

    @Nested
    @DisplayName("polyligne encodée, précision 5")
    class EnPolyligne {

        @Test
        @DisplayName("l'exemple de référence du format s'encode et se décode à l'identique")
        void reference() {
            List<Coordonnees> points = List.of(new Coordonnees(38.5, -120.2), new Coordonnees(40.7, -120.95),
                    new Coordonnees(43.252, -126.453));

            assertThat(Polyligne.encoder(points)).isEqualTo("_p~iF~ps|U_ulLnnqC_mqNvxq`@");
            assertThat(Polyligne.decoder("_p~iF~ps|U_ulLnnqC_mqNvxq`@")).isEqualTo(points);
        }

        @Test
        @DisplayName("aller-retour sur les deux hémisphères; rien ne s'encode en rien")
        void allerRetour() {
            List<Coordonnees> points = List.of(CLSC, new Coordonnees(-33.86785, 151.20732), new Coordonnees(0, 0));
            assertThat(Polyligne.decoder(Polyligne.encoder(points))).isEqualTo(points);
            assertThat(Polyligne.encoder(List.of())).isEmpty();
            assertThat(Polyligne.decoder("")).isEmpty();
        }

        @Test
        @DisplayName("refus : absente, tronquée, hors de l'alphabet")
        void refus() {
            assertThatThrownBy(() -> Polyligne.decoder(null)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("texte");
            assertThatThrownBy(() -> Polyligne.decoder("_p~iF")).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("tronquée");
            assertThatThrownBy(() -> Polyligne.decoder("_p~")).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("tronquée");
            assertThatThrownBy(() -> Polyligne.decoder("ab cd")).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("alphabet");
            assertThatThrownBy(() -> Polyligne.decoder("ab\u007fcd")).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("alphabet");
        }
    }

    @Test
    @DisplayName("un tracé garde sa géométrie et ses passages, et se relit de sa forme rangée")
    void trace() {
        String geometrie = Polyligne.encoder(List.of(CLSC, new Coordonnees(48.44, -68.53), NAZARETH));
        TraceDeRoute trace = new TraceDeRoute(geometrie, List.of(CLSC, NAZARETH));

        assertThat(trace.points()).hasSize(3).startsWith(CLSC).endsWith(NAZARETH);
        assertThat(TraceDeRoute.relu(trace.polyligne(), trace.passagesEncodes())).isEqualTo(trace);
    }

    @Test
    @DisplayName("refus : sans géométrie, avec moins de deux passages, une géométrie d'un seul point")
    void refusDuTrace() {
        String geometrie = Polyligne.encoder(List.of(CLSC, NAZARETH));
        assertThatThrownBy(() -> new TraceDeRoute(null, List.of(CLSC, NAZARETH)))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("géométrie");
        assertThatThrownBy(() -> new TraceDeRoute(" ", List.of(CLSC, NAZARETH)))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("géométrie");
        assertThatThrownBy(() -> new TraceDeRoute(geometrie, List.of(CLSC)))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("deux points de passage");
        assertThatThrownBy(() -> new TraceDeRoute(geometrie, null))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("deux points de passage");
        assertThatThrownBy(() -> new TraceDeRoute(Polyligne.encoder(List.of(CLSC)), List.of(CLSC, NAZARETH)))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("au moins deux points");
    }

    @Test
    @DisplayName("une route naît sans tracé, puis le reçoit sans rien perdre du reste")
    void routeAvecTrace() {
        PlanDeRoutes.Etape etape = new PlanDeRoutes.Etape(UUID.randomUUID(), Instant.EPOCH, Instant.EPOCH, 60, 900);
        PlanDeRoutes.Route route = new PlanDeRoutes.Route("inf.a", List.of(etape), 120, 1000);
        TraceDeRoute trace = new TraceDeRoute(Polyligne.encoder(List.of(CLSC, NAZARETH, CLSC)),
                List.of(CLSC, NAZARETH, CLSC));

        assertThat(route.trace()).isEmpty();
        assertThat(new PlanDeRoutes.Route("inf.a", List.of(etape), 120, 1000, null).trace()).isEmpty();
        PlanDeRoutes.Route tracee = route.avecTrace(trace);
        assertThat(tracee.trace()).contains(trace);
        assertThat(tracee).usingRecursiveComparison().ignoringFields("trace").isEqualTo(route);
    }
}
