package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.planification.PlanifierLesRoutes;
import ca.vinaitsolution.telesoin.domain.route.Coordonnees;
import ca.vinaitsolution.telesoin.domain.route.MatriceDeDeplacements;
import ca.vinaitsolution.telesoin.domain.route.MoteurDeRoutesIndisponible;
import ca.vinaitsolution.telesoin.domain.route.ProblemeDeRoutes;
import ca.vinaitsolution.telesoin.infrastructure.route.GeocodeurNominatim;
import ca.vinaitsolution.telesoin.infrastructure.route.MatriceOsrm;
import ca.vinaitsolution.telesoin.infrastructure.route.OptimiseurVroom;
import ca.vinaitsolution.telesoin.infrastructure.route.TraceOsrm;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Choix des moteurs des routes (ADR-0062) : chacun à son adresse; sans adresse, indisponible et nommé. */
@DisplayName("Moteurs des routes (ADR-0062)")
class ConfigurationDesRoutesTest {

    @Test
    @DisplayName("avec leurs adresses, les moteurs sont ceux de Nominatim, OSRM (matrice et tracés) et VROOM")
    void configures() {
        PlanifierLesRoutes.Moteurs moteurs = ConfigurationDesRoutes.moteurs("http://geocodeur:8080",
                "http://osrm:5000", "http://vroom:3000");
        assertThat(moteurs.geocodeur()).isInstanceOf(GeocodeurNominatim.class);
        assertThat(moteurs.matrices()).isInstanceOf(MatriceOsrm.class);
        assertThat(moteurs.optimiseur()).isInstanceOf(OptimiseurVroom.class);
        assertThat(moteurs.traces()).isInstanceOf(TraceOsrm.class);
    }

    @Test
    @DisplayName("sans adresse, chaque moteur se dit indisponible au premier usage, en nommant son réglage")
    void indisponibles() {
        PlanifierLesRoutes.Moteurs moteurs = ConfigurationDesRoutes.moteurs("", null, " ");
        assertThatThrownBy(() -> moteurs.geocodeur().geocoder("1, rue A")).isInstanceOf(MoteurDeRoutesIndisponible.class)
                .hasMessageContaining("telesoin.routes.geocodeur");
        assertThatThrownBy(() -> moteurs.matrices().entre(List.of(new Coordonnees(48, -68))))
                .isInstanceOf(MoteurDeRoutesIndisponible.class).hasMessageContaining("telesoin.routes.itineraires");
        assertThatThrownBy(() -> moteurs.optimiseur().optimiser(new ProblemeDeRoutes(LocalDate.of(2026, 11, 24),
                List.of(), List.of()), new MatriceDeDeplacements(new long[0][0], new long[0][0])))
                .isInstanceOf(MoteurDeRoutesIndisponible.class).hasMessageContaining("telesoin.routes.optimiseur");
        assertThatThrownBy(() -> moteurs.traces().par(List.of(new Coordonnees(48, -68), new Coordonnees(48.1, -68))))
                .isInstanceOf(MoteurDeRoutesIndisponible.class).hasMessageContaining("telesoin.routes.itineraires");
    }

    @Test
    @DisplayName("ADR-0144 : la reprise des tracés suit OSRM à son adresse; sans adresse, elle n'a aucun service")
    void repriseDesTraces() {
        assertThat(ConfigurationDesRoutes.serviceDesTraces("http://osrm:5000").calcul())
                .hasValueSatisfying(calcul -> assertThat(calcul).isInstanceOf(TraceOsrm.class));
        assertThat(ConfigurationDesRoutes.serviceDesTraces(null).calcul()).isEmpty();
        assertThat(ConfigurationDesRoutes.serviceDesTraces(" ").calcul()).isEmpty();
    }
}
