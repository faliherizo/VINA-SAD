package ca.vinaitsolution.telesoin.domain.route;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.route.RouteExecutee.EtapeExecutee;
import ca.vinaitsolution.telesoin.domain.route.RouteExecutee.Ponctualite;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Critère 6.6 (ADR-0070) : la route exécutée, comparée à la route planifiée, et le motif de ses écarts. */
@DisplayName("Route exécutée et motifs des écarts (critère 6.6)")
class RouteExecuteeTest {

    private static final Instant NEUF_HEURES = Instant.parse("2026-11-24T14:00:00Z");
    private static final Duration QUINZE_MINUTES = Duration.ofMinutes(15);
    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("SQ-CN");

    private static UUID visite(int rang) {
        return new UUID(66, rang);
    }

    /** Trois visites prévues à 9 h, 10 h et 11 h, de 45 minutes chacune. */
    private static PlanDeRoutes.Route route() {
        return new PlanDeRoutes.Route("inf.a", List.of(etape(1, 0), etape(2, 60), etape(3, 120)), 0, 0);
    }

    private static PlanDeRoutes.Etape etape(int rang, int minutes) {
        Instant arrivee = NEUF_HEURES.plus(Duration.ofMinutes(minutes));
        return new PlanDeRoutes.Etape(visite(rang), arrivee, arrivee.plus(Duration.ofMinutes(45)), 600, 2500);
    }

    private static Intervalle reelle(int minutesApresNeufHeures) {
        Instant debut = NEUF_HEURES.plus(Duration.ofMinutes(minutesApresNeufHeures));
        return new Intervalle(debut, debut.plus(Duration.ofMinutes(40)));
    }

    @Nested
    @DisplayName("comparaison")
    class Comparaison {

        @Test
        @DisplayName("à l'heure dans la tolérance, en retard, en avance; l'ordre réel suit les arrivées réelles")
        void ponctualites() {
            List<EtapeExecutee> etapes = RouteExecutee.comparer(route(), Map.of(visite(1), reelle(15),
                    visite(2), reelle(90), visite(3), reelle(100)), QUINZE_MINUTES);

            assertThat(etapes).extracting(EtapeExecutee::rangPrevu, EtapeExecutee::ponctualite,
                    EtapeExecutee::ecartMinutes, EtapeExecutee::rangReel, EtapeExecutee::horsSequence).containsExactly(
                    org.assertj.core.groups.Tuple.tuple(1, Ponctualite.A_L_HEURE, 15L, Optional.of(1), false),
                    org.assertj.core.groups.Tuple.tuple(2, Ponctualite.EN_RETARD, 30L, Optional.of(2), false),
                    org.assertj.core.groups.Tuple.tuple(3, Ponctualite.EN_AVANCE, -20L, Optional.of(3), false));
            assertThat(etapes.getFirst().aJustifier()).isFalse();
            assertThat(etapes.get(1).aJustifier()).isTrue();
            assertThat(etapes.getFirst().reelle()).contains(reelle(15));
            assertThat(etapes.getFirst().arriveePrevue()).isEqualTo(NEUF_HEURES);
            assertThat(etapes.getFirst().departPrevu()).isEqualTo(NEUF_HEURES.plus(Duration.ofMinutes(45)));
            assertThat(etapes.getFirst().occurrence()).isEqualTo(visite(1));
        }

        @Test
        @DisplayName("une visite faite avant la précédente est hors séquence, même à l'heure")
        void horsSequence() {
            List<EtapeExecutee> etapes = RouteExecutee.comparer(route(), Map.of(visite(1), reelle(70),
                    visite(2), reelle(55)), QUINZE_MINUTES);

            assertThat(etapes).extracting(EtapeExecutee::rangReel, EtapeExecutee::horsSequence).containsExactly(
                    org.assertj.core.groups.Tuple.tuple(Optional.of(2), true),
                    org.assertj.core.groups.Tuple.tuple(Optional.of(1), true),
                    org.assertj.core.groups.Tuple.tuple(Optional.empty(), false));
            assertThat(etapes.get(1).ponctualite()).isEqualTo(Ponctualite.A_L_HEURE);
            assertThat(etapes.get(1).aJustifier()).as("hors séquence, donc à justifier").isTrue();
        }

        @Test
        @DisplayName("une visite sans service rendu confirmé est non constatée, et à justifier")
        void nonConstatee() {
            EtapeExecutee etape = RouteExecutee.comparer(route(), Map.of(), Duration.ZERO).getFirst();

            assertThat(etape.ponctualite()).isEqualTo(Ponctualite.NON_CONSTATEE);
            assertThat(etape.reelle()).isEmpty();
            assertThat(etape.ecartMinutes()).isZero();
            assertThat(etape.aJustifier()).isTrue();
        }

        @Test
        @DisplayName("la tolérance est une durée positive ou nulle")
        void tolerance() {
            assertThatThrownBy(() -> RouteExecutee.comparer(route(), Map.of(), null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> RouteExecutee.comparer(route(), Map.of(), Duration.ofMinutes(-1)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("positive ou nulle");
        }

        @Test
        @DisplayName("chaque ponctualité se dit en clair")
        void enClair() {
            assertThat(Ponctualite.A_L_HEURE.enClair()).isEqualTo("À l'heure");
            assertThat(Ponctualite.EN_RETARD.enClair()).isEqualTo("Arrivée en retard");
            assertThat(Ponctualite.EN_AVANCE.enClair()).isEqualTo("Arrivée en avance");
            assertThat(Ponctualite.NON_CONSTATEE.enClair()).startsWith("Non constatée");
        }
    }

    @Nested
    @DisplayName("justification d'un écart")
    class Justification {

        private final IdentifiantValeur circulation = new IdentifiantValeur(new UUID(67, 1));

        private JustificationDEcart justifier(String precision, String par) {
            return new JustificationDEcart(new UUID(68, 1), ICI, visite(1), circulation, precision, par, NEUF_HEURES);
        }

        @Test
        @DisplayName("porte son motif et une précision épurée; une précision vide n'en est pas une")
        void valide() {
            assertThat(justifier("  Pont fermé  ", "pilote").precision()).isEqualTo("Pont fermé");
            assertThat(justifier("   ", "pilote").precision()).isNull();
            assertThat(justifier(null, "pilote").precision()).isNull();
            assertThat(justifier("x".repeat(JustificationDEcart.PRECISION_MAXIMALE), "pilote").precision())
                    .hasSize(JustificationDEcart.PRECISION_MAXIMALE);
        }

        @Test
        @DisplayName("refuse une justification sans visite, sans motif, sans date, sans auteur ou trop longue")
        void invalide() {
            assertThatThrownBy(() -> new JustificationDEcart(null, ICI, visite(1), circulation, null, "p", NEUF_HEURES))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new JustificationDEcart(new UUID(1, 1), null, visite(1), circulation, null, "p",
                    NEUF_HEURES)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new JustificationDEcart(new UUID(1, 1), ICI, null, circulation, null, "p",
                    NEUF_HEURES)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new JustificationDEcart(new UUID(1, 1), ICI, visite(1), null, null, "p",
                    NEUF_HEURES)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new JustificationDEcart(new UUID(1, 1), ICI, visite(1), circulation, null, "p",
                    null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> justifier(null, null)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("auteur");
            assertThatThrownBy(() -> justifier(null, " ")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> justifier("x".repeat(JustificationDEcart.PRECISION_MAXIMALE + 1), "pilote"))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("600");
        }
    }
}
