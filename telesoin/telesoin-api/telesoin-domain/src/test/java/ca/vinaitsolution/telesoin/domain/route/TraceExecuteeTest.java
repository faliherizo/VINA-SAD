package ca.vinaitsolution.telesoin.domain.route;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Critère 6.6 (ADR-0207) : le tracé de la route exécutée, réglé par l'établissement et minimisé avant d'être gardé. */
@DisplayName("Tracé de la route exécutée (critère 6.6, ADR-0207)")
class TraceExecuteeTest {

    private static final Instant HUIT_HEURES = Instant.parse("2026-11-24T13:00:00Z");
    private static final ReglesDeLaTraceExecutee ALLUMEE = new ReglesDeLaTraceExecutee(true, 30, 50);

    private static TraceExecutee.Releve releve(int minutes, double latitude, double longitude, double precision) {
        return new TraceExecutee.Releve(HUIT_HEURES.plusSeconds(minutes * 60L), latitude, longitude, precision);
    }

    @Nested
    @DisplayName("réglage de l'établissement")
    class Reglage {

        @Test
        @DisplayName("éteint par défaut, trente jours, grille de 50 m, incertitude tolérée de 250 m")
        void parDefaut() {
            ReglesDeLaTraceExecutee eteinte = ReglesDeLaTraceExecutee.eteinte();
            assertThat(eteinte.recueillie()).isFalse();
            assertThat(eteinte.conservationJours()).isEqualTo(30);
            assertThat(eteinte.pasMetres()).isEqualTo(50);
            assertThat(eteinte.incertitudeMaximaleMetres()).isEqualTo(250);
        }

        @Test
        @DisplayName("la conservation va de 1 à 90 jours, et la grille de 50 à 1000 m : la minimisation ne s'affaiblit pas")
        void bornes() {
            assertThatThrownBy(() -> new ReglesDeLaTraceExecutee(true, 0, 50)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("1 à 90 jours");
            assertThatThrownBy(() -> new ReglesDeLaTraceExecutee(true, 91, 50)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ReglesDeLaTraceExecutee(true, 30, 49)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("entre 50 et 1000 m");
            assertThatThrownBy(() -> new ReglesDeLaTraceExecutee(true, 30, 1001))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThat(new ReglesDeLaTraceExecutee(true, 1, 1000).conservationJours()).isEqualTo(1);
            assertThat(new ReglesDeLaTraceExecutee(true, 90, 50).conservationJours()).isEqualTo(90);
        }

        @Test
        @DisplayName("une trace se garde le jour même et les jours de la conservation, pas avant")
        void conservation() {
            LocalDate aujourdHui = LocalDate.of(2026, 12, 9);
            ReglesDeLaTraceExecutee troisJours = new ReglesDeLaTraceExecutee(true, 3, 50);
            assertThat(troisJours.premierJourConserve(aujourdHui)).isEqualTo(LocalDate.of(2026, 12, 7));
            assertThat(troisJours.conserve(aujourdHui, aujourdHui)).isTrue();
            assertThat(troisJours.conserve(LocalDate.of(2026, 12, 7), aujourdHui)).isTrue();
            assertThat(troisJours.conserve(LocalDate.of(2026, 12, 6), aujourdHui)).isFalse();
            assertThat(troisJours.conserve(LocalDate.of(2026, 12, 10), aujourdHui)).isTrue();
        }
    }

    @Nested
    @DisplayName("minimisation")
    class Minimisation {

        @Test
        @DisplayName("chaque position est ramenée au centre de sa case : deux relevés voisins se confondent")
        void grille() {
            Coordonnees un = TraceExecutee.surLaGrille(48.44890, -68.52300, 50);
            Coordonnees voisin = TraceExecutee.surLaGrille(48.44895, -68.52305, 50);
            assertThat(voisin).isEqualTo(un);
            assertThat(Math.abs(un.latitude() - 48.4489)).isLessThan(0.0003);
            assertThat(Math.abs(un.longitude() + 68.523)).isLessThan(0.0004);
            Coordonnees plusLoin = TraceExecutee.surLaGrille(48.45000, -68.52300, 50);
            assertThat(plusLoin).isNotEqualTo(un);
            assertThat(TraceExecutee.surLaGrille(48.44890, -68.52300, 1000))
                    .isNotEqualTo(TraceExecutee.surLaGrille(48.44890, -68.52300, 50));
        }

        @Test
        @DisplayName("la grille reste sur la Terre, jusqu'aux pôles et à l'antiméridien")
        void extremes() {
            Coordonnees pole = TraceExecutee.surLaGrille(90, 180, 1000);
            assertThat(pole.latitude()).isLessThanOrEqualTo(90);
            assertThat(pole.longitude()).isLessThanOrEqualTo(180);
            Coordonnees sud = TraceExecutee.surLaGrille(-90, -180, 1000);
            assertThat(sud.latitude()).isGreaterThanOrEqualTo(-90);
            assertThat(sud.longitude()).isGreaterThanOrEqualTo(-180);
        }

        @Test
        @DisplayName("les relevés sont gardés dans l'ordre du temps; deux successifs dans la même case n'en font qu'un")
        void ordreEtDoublons() {
            List<PositionDeTrace> gardees = TraceExecutee.minimiser(List.of(
                    releve(10, 48.4500, -68.5300, 20),
                    releve(0, 48.4489, -68.5230, 10),
                    releve(5, 48.44891, -68.52301, 15),
                    releve(20, 48.4489, -68.5230, 10)), ALLUMEE);
            assertThat(gardees).extracting(PositionDeTrace::releveeA).containsExactly(HUIT_HEURES,
                    HUIT_HEURES.plusSeconds(600), HUIT_HEURES.plusSeconds(1200));
            assertThat(gardees.getFirst().point()).isEqualTo(gardees.getLast().point());
        }

        @Test
        @DisplayName("un relevé trop incertain, d'incertitude inconnue ou hors de la Terre n'est pas gardé")
        void inexploitables() {
            assertThat(TraceExecutee.minimiser(List.of(
                    releve(0, 48.4489, -68.5230, 251),
                    releve(1, 48.4489, -68.5230, -1),
                    releve(2, 91, -68.5230, 10),
                    releve(3, -91, -68.5230, 10),
                    releve(4, 48.4489, 181, 10),
                    releve(5, 48.4489, -181, 10)), ALLUMEE)).isEmpty();
            assertThat(TraceExecutee.minimiser(List.of(releve(0, 48.4489, -68.5230, 250)), ALLUMEE)).hasSize(1);
        }

        @Test
        @DisplayName("un relevé porte son instant; une position gardée, son instant et son point")
        void refus() {
            assertThatThrownBy(() -> new TraceExecutee.Releve(null, 48, -68, 10)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PositionDeTrace(null, new Coordonnees(48, -68)))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PositionDeTrace(HUIT_HEURES, null)).isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("pendant la tournée seulement")
    class Tournee {

        private final List<PositionDeTrace> journee = List.of(
                new PositionDeTrace(HUIT_HEURES, new Coordonnees(48.40, -68.50)),
                new PositionDeTrace(HUIT_HEURES.plusSeconds(3600), new Coordonnees(48.41, -68.51)),
                new PositionDeTrace(HUIT_HEURES.plusSeconds(7200), new Coordonnees(48.42, -68.52)),
                new PositionDeTrace(HUIT_HEURES.plusSeconds(10_800), new Coordonnees(48.43, -68.53)));

        @Test
        @DisplayName("la tournée va du début de la première visite faite à la fin de la dernière; aucune sans visite")
        void periode() {
            Intervalle premiere = new Intervalle(HUIT_HEURES.plusSeconds(3600), HUIT_HEURES.plusSeconds(5400));
            Intervalle derniere = new Intervalle(HUIT_HEURES.plusSeconds(6000), HUIT_HEURES.plusSeconds(7200));
            assertThat(TraceExecutee.tournee(List.of(derniere, premiere)))
                    .contains(new Intervalle(premiere.debut(), derniere.fin()));
            assertThat(TraceExecutee.tournee(List.of())).isEmpty();
        }

        @Test
        @DisplayName("les positions hors de la tournée ne se montrent pas, bornes comprises")
        void restreinte() {
            Optional<Intervalle> tournee = Optional.of(new Intervalle(HUIT_HEURES.plusSeconds(3600),
                    HUIT_HEURES.plusSeconds(7200)));
            assertThat(TraceExecutee.pendant(journee, tournee)).extracting(PositionDeTrace::releveeA)
                    .containsExactly(HUIT_HEURES.plusSeconds(3600), HUIT_HEURES.plusSeconds(7200));
            assertThat(TraceExecutee.pendant(journee, Optional.empty())).isEmpty();
        }

        @Test
        @DisplayName("le tracé s'encode en polyligne de précision 5, relue telle quelle")
        void encodage() {
            assertThat(Polyligne.decoder(TraceExecutee.encoder(journee)))
                    .containsExactlyElementsOf(journee.stream().map(PositionDeTrace::point).toList());
        }
    }
}
