package ca.vinaitsolution.telesoin.application.planification;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.planification.EcartALaRegleDeTravail;
import ca.vinaitsolution.telesoin.domain.planification.RegleDeTravail;
import java.time.Duration;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** US-583 — un écart à une règle de travail se dit en toutes lettres : la règle, la limite, et de combien. */
@DisplayName("Écarts aux règles de travail en clair (US-583)")
class EcartsEnClairTest {

    private static final LocalDate MARDI = LocalDate.of(2026, 11, 24);

    @Test
    @DisplayName("repos, journée et semaine")
    void ecarts() {
        assertThat(LectureDeLAgenda.ecartEnClair(new EcartALaRegleDeTravail(RegleDeTravail.REPOS_MINIMAL,
                Duration.ofHours(12), Duration.ofMinutes(570), MARDI)))
                .isEqualTo("repos de 9 h 30 entre deux journées (le 2026-11-24), minimum 12 h : il manque 2 h 30");
        assertThat(LectureDeLAgenda.ecartEnClair(new EcartALaRegleDeTravail(RegleDeTravail.HEURES_PAR_JOUR,
                Duration.ofHours(8), Duration.ofMinutes(510), MARDI)))
                .isEqualTo("8 h 30 prévues le 2026-11-24, maximum 8 h par jour : dépassement de 30 min");
        assertThat(LectureDeLAgenda.ecartEnClair(new EcartALaRegleDeTravail(RegleDeTravail.HEURES_PAR_SEMAINE,
                Duration.ofHours(40), Duration.ofHours(41), MARDI)))
                .isEqualTo("41 h prévues la semaine du 2026-11-24, maximum 40 h par semaine : dépassement de 1 h");
    }

    @Test
    @DisplayName("durées : minutes, heures pleines, heures et minutes; une durée négative se dit zéro")
    void durees() {
        assertThat(LectureDeLAgenda.duree(Duration.ofMinutes(45))).isEqualTo("45 min");
        assertThat(LectureDeLAgenda.duree(Duration.ofMinutes(65))).isEqualTo("1 h 05");
        assertThat(LectureDeLAgenda.duree(Duration.ZERO)).isEqualTo("0 h");
        assertThat(LectureDeLAgenda.duree(Duration.ofMinutes(-30))).isEqualTo("0 h");
    }
}
