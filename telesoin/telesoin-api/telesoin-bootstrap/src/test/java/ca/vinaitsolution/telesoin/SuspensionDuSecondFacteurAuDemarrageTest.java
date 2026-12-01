package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.identite.SuspensionDuSecondFacteur;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Suspension du second facteur lue au démarrage (TELESOIN_SECOND_FACTEUR_SUSPENDU_JUSQUA)")
class SuspensionDuSecondFacteurAuDemarrageTest {

    private static final Clock HORLOGE = Clock.fixed(Instant.parse("2026-12-01T03:00:00Z"), ZoneOffset.UTC);

    @Test
    @DisplayName("vide : aucune suspension; une date : jusqu'à minuit, heure de Québec, au soir de ce jour")
    void lecture() {
        assertThat(ConfigurationFederation.suspension("", HORLOGE)).isEqualTo(SuspensionDuSecondFacteur.AUCUNE);
        assertThat(ConfigurationFederation.suspension(null, HORLOGE)).isEqualTo(SuspensionDuSecondFacteur.AUCUNE);
        assertThat(ConfigurationFederation.suspension(" 2026-12-07 ", HORLOGE).jusqua())
                .isEqualTo(Optional.of(Instant.parse("2026-12-08T05:00:00Z")));
        assertThat(ConfigurationFederation.suspension("2026-12-02T12:00:00Z", HORLOGE).jusqua())
                .isEqualTo(Optional.of(Instant.parse("2026-12-02T12:00:00Z")));
    }

    @Test
    @DisplayName("une échéance passée ne suspend rien; au-delà de 14 jours, le démarrage échoue")
    void bornes() {
        assertThat(ConfigurationFederation.suspension("2026-11-20", HORLOGE).estEnCoursA(HORLOGE.instant())).isFalse();
        assertThatThrownBy(() -> ConfigurationFederation.suspension("2027-01-31", HORLOGE))
                .isInstanceOf(RegleMetierViolee.class);
    }
}
