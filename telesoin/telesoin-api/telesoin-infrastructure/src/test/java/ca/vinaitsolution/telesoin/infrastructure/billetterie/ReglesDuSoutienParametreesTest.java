package ca.vinaitsolution.telesoin.infrastructure.billetterie;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.billetterie.DelaiCible;
import ca.vinaitsolution.telesoin.domain.billetterie.PrioriteDeSoutien;
import ca.vinaitsolution.telesoin.domain.billetterie.ReglesDuSoutien;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Règles du soutien lues dans les réglages de la plateforme (ADR-0105)")
class ReglesDuSoutienParametreesTest {

    private static final ZoneId QUEBEC = ZoneId.of("America/Toronto");

    @Test
    @DisplayName("heures, jours fériés, cibles par priorité et délai de réouverture")
    void complets() {
        Map<String, String> reglages = Map.of("telesoin.billetterie.ouverture", "07:30",
                "telesoin.billetterie.fermeture", "16:30",
                "telesoin.billetterie.jours-feries", " 2026-12-25, 2027-01-01 ,",
                "telesoin.billetterie.prise-en-charge-generale", "ouvrables:PT2H",
                "telesoin.billetterie.reponse.P1", "reception:PT30M/PT3H",
                "telesoin.billetterie.resolution.P1", "horloge:PT3H",
                "telesoin.billetterie.resolution.P4", " ",
                "telesoin.billetterie.delai-de-reouverture", "P7D");
        ReglesDuSoutien regles = ReglesDuSoutienParametrees.lire(reglages::get, QUEBEC);
        assertThat(regles.calendrier().fuseau()).isEqualTo(QUEBEC);
        assertThat(regles.calendrier().ouverture()).isEqualTo(LocalTime.of(7, 30));
        assertThat(regles.calendrier().fermeture()).isEqualTo(LocalTime.of(16, 30));
        assertThat(regles.calendrier().joursFeries()).containsExactlyInAnyOrder(LocalDate.of(2026, 12, 25),
                LocalDate.of(2027, 1, 1));
        assertThat(regles.priseEnChargeGenerale()).contains(new DelaiCible.EnHeuresOuvrables(Duration.ofHours(2)));
        assertThat(regles.reponse(PrioriteDeSoutien.P1)).isPresent();
        assertThat(regles.reponse(PrioriteDeSoutien.P2)).isEmpty();
        assertThat(regles.resolution(PrioriteDeSoutien.P1)).contains(new DelaiCible.EnHeuresDHorloge(
                Duration.ofHours(3)));
        assertThat(regles.resolution(PrioriteDeSoutien.P4)).isEmpty();
        assertThat(regles.delaiDeReouverture()).contains(Duration.ofDays(7));
    }

    @Test
    @DisplayName("rien de réglé : 8 h à 17 h, aucun jour férié, aucune cible, aucun délai de réouverture")
    void vides() {
        ReglesDuSoutien regles = ReglesDuSoutienParametrees.lire(nom -> null, QUEBEC);
        assertThat(regles.calendrier().ouverture()).isEqualTo(LocalTime.of(8, 0));
        assertThat(regles.calendrier().fermeture()).isEqualTo(LocalTime.of(17, 0));
        assertThat(regles.calendrier().joursFeries()).isEmpty();
        assertThat(regles.priseEnChargeGenerale()).isEmpty();
        assertThat(regles.reponses()).isEmpty();
        assertThat(regles.resolutions()).isEmpty();
        assertThat(regles.delaiDeReouverture()).isEmpty();
    }

    @Test
    @DisplayName("un réglage illisible fait refuser le démarrage")
    void illisibles() {
        assertThatThrownBy(() -> ReglesDuSoutienParametrees.lire(Map.of("telesoin.billetterie.reponse.P3",
                "douze heures")::get, QUEBEC)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> ReglesDuSoutienParametrees.lire(Map.of("telesoin.billetterie.jours-feries",
                "Noël")::get, QUEBEC)).isInstanceOf(DateTimeParseException.class);
    }
}
