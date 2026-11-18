package ca.vinaitsolution.telesoin.domain.partage;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("DYN-05 — calendrier des établissements")
class CalendrierDesEtablissementsTest {

    /** 2026-03-01 06:30 UTC : le 1er mars à Toronto (1 h 30), encore le 28 février à Vancouver (22 h 30). */
    private static final Clock PLATEFORME = Clock.fixed(Instant.parse("2026-03-01T06:30:00Z"), ZoneOffset.UTC);
    private static final IdentifiantEtablissement TORONTO = new IdentifiantEtablissement("TOR");
    private static final IdentifiantEtablissement VANCOUVER = new IdentifiantEtablissement("VAN");

    private final CalendrierDesEtablissements calendrier = etablissement -> PLATEFORME.withZone(
            etablissement.equals(VANCOUVER) ? ZoneId.of("America/Vancouver") : ZoneId.of("America/Toronto"));

    @Test
    @DisplayName("au même instant, chaque établissement a son propre aujourd'hui")
    void aujourdHuiParEtablissement() {
        assertThat(calendrier.aujourdHui(TORONTO)).isEqualTo(LocalDate.of(2026, 3, 1));
        assertThat(calendrier.aujourdHui(VANCOUVER)).isEqualTo(LocalDate.of(2026, 2, 28));
        assertThat(calendrier.horlogeDe(VANCOUVER).instant()).isEqualTo(PLATEFORME.instant());
    }
}
