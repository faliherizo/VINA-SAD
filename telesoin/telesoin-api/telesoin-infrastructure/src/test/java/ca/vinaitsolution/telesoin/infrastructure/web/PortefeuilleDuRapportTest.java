package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.rapport.PortefeuilleRapport;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Bornes par défaut d'un rapport, lues à l'horloge injectée.
 *
 * <p>Avant, la fin par défaut était {@code Instant.now()} : un test ne pouvait pas la fixer, et le
 * rapport se datait à une heure que le cas d'utilisation, lui, ne lisait pas.
 */
@DisplayName("Portefeuille par défaut d'un rapport")
class PortefeuilleDuRapportTest {

    private static final Instant FIGE = Instant.parse("2020-02-29T04:30:00Z");

    private final RapportController controleur =
            new RapportController(null, null, null, Clock.fixed(FIGE, ZoneOffset.UTC));

    @Test
    @DisplayName("sans bornes, trente jours jusqu'à l'instant de l'horloge injectée")
    void trenteJoursJusquALHorloge() {
        PortefeuilleRapport portefeuille = controleur.portefeuille(null, null, null);

        assertThat(portefeuille.fin()).isEqualTo(FIGE);
        assertThat(portefeuille.debut()).isEqualTo(FIGE.minus(Duration.ofDays(30)));
    }

    @Test
    @DisplayName("un nombre de jours se compte depuis l'horloge injectée")
    void joursDepuisLHorloge() {
        assertThat(controleur.portefeuille(null, FIGE, 7).debut())
                .isEqualTo(FIGE.minus(Duration.ofDays(7)));
    }

    @Test
    @DisplayName("des bornes explicites l'emportent sur l'horloge")
    void bornesExplicites() {
        Instant debut = Instant.parse("2019-01-01T00:00:00Z");
        Instant fin = Instant.parse("2019-02-01T00:00:00Z");

        PortefeuilleRapport portefeuille = controleur.portefeuille(debut, fin, 7);

        assertThat(portefeuille.debut()).isEqualTo(debut);
        assertThat(portefeuille.fin()).isEqualTo(fin);
    }
}
