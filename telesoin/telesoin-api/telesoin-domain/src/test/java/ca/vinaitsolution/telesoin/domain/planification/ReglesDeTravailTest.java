package ca.vinaitsolution.telesoin.domain.planification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.horaire.DisponibiliteEffective;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.planification.ControleDeLAssignation.Situation;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * US-583 (ADR-0185) — repos minimal, heures par jour et par semaine : un écart est un conflit REGLE_DE_TRAVAIL qui dit
 * la règle, la limite et ce qui est prévu; compté au jour de début, au fuseau de l'établissement.
 */
@DisplayName("Règles de travail (US-583)")
class ReglesDeTravailTest {

    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");

    private static Intervalle periode(String debut, long minutes) {
        LocalDateTime local = LocalDateTime.parse(debut);
        return new Intervalle(local.atZone(TORONTO).toInstant(), local.atZone(TORONTO).toInstant()
                .plus(Duration.ofMinutes(minutes)));
    }

    private static List<Conflit> controler(Intervalle visite, List<Intervalle> autres, ReglesDeTravail regles,
                                           RegleDesConflits regle) {
        DisponibiliteEffective disponible = new DisponibiliteEffective("inf.a", visite, List.of(visite),
                List.of(visite), List.of());
        return ControleDeLAssignation.controler(new Situation("inf.a", visite, List.of(), disponible, Set.of(),
                Set.of(), true, Effectif.seul(), Set.of(), new TempsDeTravail(autres, TORONTO, regles)), regle);
    }

    private static EcartALaRegleDeTravail seulEcart(Intervalle visite, List<Intervalle> autres, ReglesDeTravail regles) {
        List<Conflit> conflits = controler(visite, autres, regles, RegleDesConflits.parDefaut());
        assertThat(conflits).singleElement().satisfies(conflit -> {
            assertThat(conflit.nature()).isEqualTo(NatureDeConflit.REGLE_DE_TRAVAIL);
            assertThat(conflit.gravite()).isEqualTo(GraviteDeConflit.AVERTISSEMENT);
        });
        return conflits.getFirst().ecarts().getFirst();
    }

    @Test
    @DisplayName("sans règle, rien n'est contrôlé, même à treize heures dans la journée")
    void sansRegle() {
        assertThat(controler(periode("2026-11-24T20:00", 60), List.of(periode("2026-11-24T06:00", 13 * 60)),
                ReglesDeTravail.aucune(), RegleDesConflits.parDefaut())).isEmpty();
        assertThat(ReglesDeTravail.enHeures(0, 0, 0).sontVides()).isTrue();
        assertThat(TempsDeTravail.sansRegle().regles().sontVides()).isTrue();
        assertThat(new TempsDeTravail(null, TORONTO, null).autresPeriodes()).isEmpty();
    }

    @Test
    @DisplayName("heures par jour : la limite franchie et le dépassement, au jour de la visite")
    void parJour() {
        EcartALaRegleDeTravail ecart = seulEcart(periode("2026-11-24T16:00", 60),
                List.of(periode("2026-11-24T08:00", 450), periode("2026-11-23T08:00", 600)),
                ReglesDeTravail.enHeures(0, 8, 0));
        assertThat(ecart.regle()).isEqualTo(RegleDeTravail.HEURES_PAR_JOUR);
        assertThat(ecart.limite()).isEqualTo(Duration.ofHours(8));
        assertThat(ecart.constate()).isEqualTo(Duration.ofMinutes(510));
        assertThat(ecart.ecart()).isEqualTo(Duration.ofMinutes(30));
        assertThat(ecart.jour()).isEqualTo(LocalDate.of(2026, 11, 24));
        assertThat(controler(periode("2026-11-24T16:00", 30), List.of(periode("2026-11-24T08:00", 450)),
                ReglesDeTravail.enHeures(0, 8, 0), RegleDesConflits.parDefaut())).as("pile à la limite").isEmpty();
    }

    @Test
    @DisplayName("heures par semaine : du lundi au dimanche, le lundi de la semaine nommé")
    void parSemaine() {
        List<Intervalle> semaine = List.of(periode("2026-11-23T07:00", 585), periode("2026-11-24T07:00", 585),
                periode("2026-11-25T07:00", 585), periode("2026-11-26T07:00", 585),
                periode("2026-11-22T07:00", 600), periode("2026-11-30T07:00", 600));
        EcartALaRegleDeTravail ecart = seulEcart(periode("2026-11-27T09:00", 120), semaine,
                ReglesDeTravail.enHeures(0, 0, 40));
        assertThat(ecart.regle()).isEqualTo(RegleDeTravail.HEURES_PAR_SEMAINE);
        assertThat(ecart.constate()).isEqualTo(Duration.ofMinutes(2460));
        assertThat(ecart.ecart()).isEqualTo(Duration.ofHours(1));
        assertThat(ecart.jour()).isEqualTo(LocalDate.of(2026, 11, 23));
    }

    @Test
    @DisplayName("repos minimal : avec la veille, avec le lendemain; le plus court des deux est dit")
    void repos() {
        EcartALaRegleDeTravail veille = seulEcart(periode("2026-11-24T07:00", 60),
                List.of(periode("2026-11-23T20:00", 120)), ReglesDeTravail.enHeures(12, 0, 0));
        assertThat(veille.regle()).isEqualTo(RegleDeTravail.REPOS_MINIMAL);
        assertThat(veille.constate()).isEqualTo(Duration.ofHours(9));
        assertThat(veille.ecart()).isEqualTo(Duration.ofHours(3));
        EcartALaRegleDeTravail lendemain = seulEcart(periode("2026-11-24T20:00", 60),
                List.of(periode("2026-11-25T06:00", 60)), ReglesDeTravail.enHeures(12, 0, 0));
        assertThat(lendemain.constate()).isEqualTo(Duration.ofHours(9));
        EcartALaRegleDeTravail deux = seulEcart(periode("2026-11-24T08:00", 600),
                List.of(periode("2026-11-23T21:00", 60), periode("2026-11-25T02:00", 60)),
                ReglesDeTravail.enHeures(12, 0, 0));
        assertThat(deux.constate()).as("10 h après la veille, 8 h avant le lendemain").isEqualTo(Duration.ofHours(8));
        assertThat(controler(periode("2026-11-24T08:00", 60), List.of(periode("2026-11-23T08:00", 60),
                periode("2026-11-24T10:00", 60)), ReglesDeTravail.enHeures(12, 0, 0), RegleDesConflits.parDefaut()))
                .as("23 h de repos, et une autre période le même jour n'est pas un repos").isEmpty();
    }

    @Test
    @DisplayName("toutes les règles franchies à la fois : un conflit, trois écarts; l'établissement peut bloquer")
    void toutesEtBlocage() {
        List<Intervalle> autres = List.of(periode("2026-11-23T22:00", 60), periode("2026-11-24T06:00", 600));
        RegleDesConflits bloquante = new RegleDesConflits(Map.of(NatureDeConflit.REGLE_DE_TRAVAIL,
                GraviteDeConflit.BLOCAGE));
        assertThat(controler(periode("2026-11-24T17:00", 60), autres, ReglesDeTravail.enHeures(12, 8, 10), bloquante))
                .singleElement().satisfies(conflit -> {
                    assertThat(conflit.estBloquant()).isTrue();
                    assertThat(conflit.ecarts()).extracting(EcartALaRegleDeTravail::regle).containsExactly(
                            RegleDeTravail.REPOS_MINIMAL, RegleDeTravail.HEURES_PAR_JOUR,
                            RegleDeTravail.HEURES_PAR_SEMAINE);
                });
    }

    @Test
    @DisplayName("une règle se dit en durée positive")
    void negative() {
        assertThatThrownBy(() -> ReglesDeTravail.enHeures(-1, 0, 0)).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("durée positive");
        assertThatThrownBy(() -> new ReglesDeTravail(Optional.of(Duration.ZERO), null, null))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new ReglesDeTravail(null, Optional.of(Duration.ofHours(-2)), null))
                .isInstanceOf(RegleMetierViolee.class);
        assertThat(new ReglesDeTravail(null, null, null).sontVides()).isTrue();
        assertThat(new ReglesDeTravail(null, null, Optional.of(Duration.ofHours(1))).sontVides()).isFalse();
    }

    @Test
    @DisplayName("un conflit et une preuve sans écart en ont une liste vide")
    void sansEcart() {
        assertThat(new Conflit("i", NatureDeConflit.CHEVAUCHEMENT, GraviteDeConflit.BLOCAGE, null, null, null, null)
                .ecarts()).isEmpty();
        assertThat(new PreuveDeConflit(null, null, null, null).ecarts()).isEmpty();
    }
}
