package ca.vinaitsolution.telesoin.domain.usager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Critère 3.5 (ADR-0055) — une consigne « à deux » vaut de son début à sa fin comprise, jugée au jour de la visite. */
@DisplayName("Consigne qui exige deux intervenants (critère 3.5)")
class ConsigneExigeantDeuxIntervenantsTest {

    private static final LocalDate DEBUT = LocalDate.of(2026, 11, 24);
    private static final String EN_CLAIR = "Intervention à deux : chien agressif";

    @Test
    @DisplayName("sans fin : vaut à compter de son début, pas avant")
    void sansFin() {
        ConsigneExigeantDeuxIntervenants consigne = new ConsigneExigeantDeuxIntervenants(EN_CLAIR, DEBUT, null);
        assertThat(consigne.fin()).isEmpty();
        assertThat(consigne.vautLe(DEBUT.minusDays(1))).isFalse();
        assertThat(consigne.vautLe(DEBUT)).isTrue();
        assertThat(consigne.vautLe(DEBUT.plusYears(2))).isTrue();
    }

    @Test
    @DisplayName("avec une fin : vaut jusqu'à ce jour compris")
    void avecFin() {
        ConsigneExigeantDeuxIntervenants consigne = new ConsigneExigeantDeuxIntervenants(EN_CLAIR, DEBUT,
                Optional.of(DEBUT.plusDays(6)));
        assertThat(consigne.vautLe(DEBUT.plusDays(6))).isTrue();
        assertThat(consigne.vautLe(DEBUT.plusDays(7))).isFalse();
    }

    @Test
    @DisplayName("se dit en clair, avec son début")
    void refusee() {
        assertThatThrownBy(() -> new ConsigneExigeantDeuxIntervenants(null, DEBUT, Optional.empty()))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new ConsigneExigeantDeuxIntervenants(" ", DEBUT, Optional.empty()))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new ConsigneExigeantDeuxIntervenants(EN_CLAIR, null, Optional.empty()))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("début");
    }
}
