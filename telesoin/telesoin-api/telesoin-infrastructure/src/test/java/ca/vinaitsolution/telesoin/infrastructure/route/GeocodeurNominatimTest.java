package ca.vinaitsolution.telesoin.infrastructure.route;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.route.Coordonnees;
import ca.vinaitsolution.telesoin.domain.route.Geocodeur;
import ca.vinaitsolution.telesoin.domain.route.MoteurDeRoutesIndisponible;
import java.net.URI;
import java.net.http.HttpClient;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Géocodeur au format de Nominatim contre son simulateur (bac à sable, ADR-0062) — contrat du port (US-651). */
@DisplayName("Géocodeur Nominatim, sur son simulateur (critère 6.1, ADR-0062)")
class GeocodeurNominatimTest extends ContratDuGeocodeur {

    private final SimulateurNominatim simulateur = new SimulateurNominatim("/bac-a-sable/adresses-rimouski.json");
    private final GeocodeurNominatim geocodeur = new GeocodeurNominatim(simulateur.adresse(), HttpClient.newHttpClient());

    @AfterEach
    void arreter() {
        simulateur.close();
    }

    @Override
    protected Geocodeur geocodeur() {
        return geocodeur;
    }

    @Override
    protected Geocodeur geocodeurInjoignable() {
        return new GeocodeurNominatim(URI.create("http://127.0.0.1:1"), HttpClient.newHttpClient());
    }

    @Override
    protected String lieuConnu() {
        return "165, rue des Gouverneurs, Rimouski";
    }

    @Override
    protected Coordonnees coordonneesDuLieuConnu() {
        return new Coordonnees(48.4489, -68.5230);
    }

    @Test
    @DisplayName("une adresse connue se localise; une inconnue ne rend rien; seule l'adresse part, limitée au Canada")
    void geocoder() {
        assertThat(geocodeur.geocoder("165, rue des Gouverneurs, Rimouski")).contains(new Coordonnees(48.4489, -68.5230));
        assertThat(geocodeur.geocoder("1, rue Inconnue, Nulle-Part")).isEmpty();
        assertThat(simulateur.requetes()).allSatisfy(requete -> assertThat(requete).contains("countrycodes=ca")
                .contains("format=jsonv2"));
        assertThat(simulateur.clients()).containsOnly(GeocodeurNominatim.CLIENT);
    }

    @Test
    @DisplayName("un géocodeur injoignable se dit, sans inventer de lieu")
    void injoignable() {
        assertThatThrownBy(() -> new GeocodeurNominatim(URI.create("http://127.0.0.1:1"), HttpClient.newHttpClient())
                .geocoder("165, rue des Gouverneurs, Rimouski")).isInstanceOf(MoteurDeRoutesIndisponible.class)
                .hasMessageContaining("ne répond pas");
    }
}
