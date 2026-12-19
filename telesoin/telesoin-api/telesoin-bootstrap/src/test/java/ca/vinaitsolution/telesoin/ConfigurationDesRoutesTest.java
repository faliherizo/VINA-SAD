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
import java.net.http.HttpClient;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import javax.net.ssl.SSLContext;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Choix des moteurs des routes (ADR-0062) : chacun à son adresse; sans adresse, indisponible et nommé. */
@DisplayName("Moteurs des routes (ADR-0062)")
class ConfigurationDesRoutesTest {

    @Test
    @DisplayName("avec leurs adresses, les moteurs sont ceux de Nominatim, OSRM (matrice et tracés) et VROOM")
    void configures() {
        PlanifierLesRoutes.Moteurs moteurs = ConfigurationDesRoutes.moteurs(new ConfigurationDesRoutes.Adresses(
                "http://geocodeur:8080", "http://osrm:5000", "http://vroom:3000"), "");
        assertThat(moteurs.geocodeur()).isInstanceOf(GeocodeurNominatim.class);
        assertThat(moteurs.matrices()).isInstanceOf(MatriceOsrm.class);
        assertThat(moteurs.optimiseur()).isInstanceOf(OptimiseurVroom.class);
        assertThat(moteurs.traces()).isInstanceOf(TraceOsrm.class);
    }

    @Test
    @DisplayName("sans adresse, chaque moteur se dit indisponible au premier usage, en nommant son réglage")
    void indisponibles() {
        PlanifierLesRoutes.Moteurs moteurs = ConfigurationDesRoutes.moteurs(new ConfigurationDesRoutes.Adresses(
                "", null, " "), null);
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
        assertThat(ConfigurationDesRoutes.serviceDesTraces("http://osrm:5000", "").calcul())
                .hasValueSatisfying(calcul -> assertThat(calcul).isInstanceOf(TraceOsrm.class));
        assertThat(ConfigurationDesRoutes.serviceDesTraces(null, "").calcul()).isEmpty();
        assertThat(ConfigurationDesRoutes.serviceDesTraces(" ", "").calcul()).isEmpty();
    }

    @Test
    @DisplayName("ADR-0277 : l'autorité interne désignée, le client ne fait confiance qu'à elle; sans elle, au magasin de la JVM")
    void autoriteDesMoteurs() throws Exception {
        Path autorite = GardeDesLiensInternesTest.autorite();

        HttpClient interne = ConfigurationDesRoutes.client(" " + autorite + " ");
        HttpClient jvm = ConfigurationDesRoutes.client(" ");

        assertThat(interne.sslContext()).isNotSameAs(SSLContext.getDefault());
        assertThat(interne.sslParameters().getProtocols()).containsExactly("TLSv1.3", "TLSv1.2");
        assertThat(interne.sslParameters().getEndpointIdentificationAlgorithm()).isEqualTo("HTTPS");
        assertThat(jvm.sslContext()).isSameAs(SSLContext.getDefault());
        assertThat(ConfigurationDesRoutes.client(null).sslContext()).isSameAs(SSLContext.getDefault());
        assertThat(ConfigurationDesRoutes.moteurs(new ConfigurationDesRoutes.Adresses("https://geocodeur:8443",
                "https://itineraires:8443", "https://optimiseur:8443"), autorite.toString()).geocodeur())
                .isInstanceOf(GeocodeurNominatim.class);
        assertThatThrownBy(() -> ConfigurationDesRoutes.client("/inexistant/ca.crt"))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("/inexistant/ca.crt");
    }

    @Test
    @DisplayName("ADR-0277 : les adresses disent si les moteurs sont utilisés, et s'ils le sont tous en https")
    void adresses() {
        assertThat(new ConfigurationDesRoutes.Adresses(null, "", " ").estUtilise()).isFalse();
        assertThat(new ConfigurationDesRoutes.Adresses(null, "", " ").estChiffre()).isTrue();
        assertThat(new ConfigurationDesRoutes.Adresses(" https://geocodeur:8443", null, "https://optimiseur:8443")
                .estChiffre()).isTrue();
        ConfigurationDesRoutes.Adresses melange = new ConfigurationDesRoutes.Adresses("https://geocodeur:8443",
                "http://itineraires:5000", "");
        assertThat(melange.estUtilise()).isTrue();
        assertThat(melange.estChiffre()).isFalse();
    }
}
