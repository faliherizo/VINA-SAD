package ca.vinaitsolution.telesoin.infrastructure.route;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.route.Coordonnees;
import ca.vinaitsolution.telesoin.domain.route.Geocodeur;
import ca.vinaitsolution.telesoin.domain.route.MoteurDeRoutesIndisponible;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Le contrat du port {@link Geocodeur} (critère 6.1, ADR-0062, US-651) : un lieu connu se localise, un lieu inconnu ne
 * rend rien — jamais un lieu inventé —, et un géocodeur injoignable le dit par une erreur typée, que la planification
 * sait traiter.
 */
public abstract class ContratDuGeocodeur {

    /** Le géocodeur, joignable. */
    protected abstract Geocodeur geocodeur();

    /** Le même géocodeur, injoignable. */
    protected abstract Geocodeur geocodeurInjoignable();

    /** Un lieu que le géocodeur connaît, et où il se trouve. */
    protected abstract String lieuConnu();

    protected abstract Coordonnees coordonneesDuLieuConnu();

    @Test
    @DisplayName("contrat : un lieu connu se localise")
    void lieuConnuLocalise() {
        assertThat(geocodeur().geocoder(lieuConnu())).contains(coordonneesDuLieuConnu());
    }

    @Test
    @DisplayName("contrat : un lieu inconnu ne rend rien, sans inventer de lieu")
    void lieuInconnu() {
        assertThat(geocodeur().geocoder("1, rue Inconnue, Nulle-Part")).isEmpty();
    }

    @Test
    @DisplayName("contrat : un géocodeur injoignable le dit par une erreur typée")
    void injoignable() {
        assertThatThrownBy(() -> geocodeurInjoignable().geocoder(lieuConnu()))
                .isInstanceOf(MoteurDeRoutesIndisponible.class);
    }
}
