package ca.vinaitsolution.telesoin.domain.journal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("Période de dépôt des témoins du journal (Devis 16.14, ADR-0135)")
class PeriodeDesTemoinsTest {

    @Test
    @DisplayName("par défaut, un quart d'heure : la fenêtre sans témoin est divisée par quatre")
    void parDefaut() {
        assertThat(PeriodeDesTemoins.parDefaut().duree()).isEqualTo(Duration.ofMinutes(15));
    }

    @ParameterizedTest
    @ValueSource(longs = {5, 15, 60})
    @DisplayName("se règle de 5 à 60 minutes, bornes comprises")
    void bornesAdmises(long minutes) {
        assertThat(new PeriodeDesTemoins(Duration.ofMinutes(minutes)).duree()).isEqualTo(Duration.ofMinutes(minutes));
    }

    @Test
    @DisplayName("refuse une période absente, plus courte que 5 minutes ou plus longue qu'une heure")
    void horsBornes() {
        for (Duration refusee : new Duration[] {null, Duration.ofMinutes(5).minusSeconds(1),
                Duration.ofHours(1).plusSeconds(1)}) {
            assertThatThrownBy(() -> new PeriodeDesTemoins(refusee)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("5 à 60 minutes");
        }
    }
}
