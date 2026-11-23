package ca.vinaitsolution.telesoin.domain.route;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.route.ApplicationDuPlan.Changement;
import ca.vinaitsolution.telesoin.domain.route.ApplicationDuPlan.EtatDeLOccurrence;
import ca.vinaitsolution.telesoin.domain.route.ApplicationDuPlan.Maintien;
import ca.vinaitsolution.telesoin.domain.route.ApplicationDuPlan.RaisonDeMaintien;
import java.time.Instant;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Critère 6.5 (ADR-0069) : le plan de routes appliqué aux assignations, et l'avis aux intervenants touchés. */
@DisplayName("Application du plan de routes et avis d'affectation (critère 6.5)")
class ApplicationDuPlanTest {

    private static final Instant MIDI = Instant.parse("2027-03-15T16:00:00Z");
    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("SQ-CN");

    private static UUID occurrence(int rang) {
        return new UUID(6, rang);
    }

    private static PlanDeRoutes plan(String intervenant, UUID... occurrences) {
        List<PlanDeRoutes.Etape> etapes = Arrays.stream(occurrences)
                .map(occurrence -> new PlanDeRoutes.Etape(occurrence, MIDI, MIDI, 0, 0)).toList();
        return new PlanDeRoutes(List.of(new PlanDeRoutes.Route(intervenant, etapes, 0, 0)), List.of());
    }

    private static EtatDeLOccurrence prevue(String... intervenants) {
        return new EtatDeLOccurrence(Set.of(intervenants), true, false);
    }

    @Nested
    @DisplayName("application du plan")
    class Application {

        @Test
        @DisplayName("une intervention sans intervenant est confiée; une autre change de mains; la sienne reste")
        void changements() {
            Map<UUID, EtatDeLOccurrence> etats = Map.of(occurrence(1), prevue(), occurrence(2), prevue("inf.b"),
                    occurrence(3), prevue("inf.a"));

            ApplicationDuPlan.Resultat resultat = ApplicationDuPlan.calculer(plan("inf.a", occurrence(1),
                    occurrence(2), occurrence(3)), etats);

            assertThat(resultat.changements()).containsExactly(
                    new Changement(occurrence(1), Optional.empty(), "inf.a"),
                    new Changement(occurrence(2), Optional.of("inf.b"), "inf.a"));
            assertThat(resultat.maintenues()).isEmpty();
        }

        @Test
        @DisplayName("introuvable, non prévue, commencée ou conjointe : laissée telle quelle, avec sa raison")
        void maintiens() {
            Map<UUID, EtatDeLOccurrence> etats = new HashMap<>();
            etats.put(occurrence(2), new EtatDeLOccurrence(Set.of("inf.b"), false, false));
            etats.put(occurrence(3), new EtatDeLOccurrence(Set.of("inf.b"), true, true));
            etats.put(occurrence(4), prevue("inf.b", "inf.c"));
            etats.put(occurrence(5), new EtatDeLOccurrence(Set.of("inf.a"), true, true));

            ApplicationDuPlan.Resultat resultat = ApplicationDuPlan.calculer(plan("inf.a", occurrence(1),
                    occurrence(2), occurrence(3), occurrence(4), occurrence(5)), etats);

            assertThat(resultat.changements()).isEmpty();
            assertThat(resultat.maintenues()).extracting(Maintien::raison).containsExactly(
                    RaisonDeMaintien.INTROUVABLE, RaisonDeMaintien.NON_PREVUE, RaisonDeMaintien.COMMENCEE,
                    RaisonDeMaintien.CONJOINTE);
            assertThat(resultat.maintenues().get(3).intervenant()).isEqualTo("inf.a");
            assertThat(RaisonDeMaintien.CONJOINTE.enClair()).contains("à la main");
        }

        @Test
        @DisplayName("un plan s'applique à l'état de ses interventions")
        void exigences() {
            assertThatThrownBy(() -> ApplicationDuPlan.calculer(null, Map.of()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> ApplicationDuPlan.calculer(plan("inf.a"), null))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("avis d'affectation")
    class Avis {

        private AvisDAffectation avis(String intervenant, String motif, String par) {
            return new AvisDAffectation(UUID.randomUUID(), ICI, intervenant, occurrence(1), MIDI,
                    AvisDAffectation.Nature.CONFIEE, motif, par, MIDI, null);
        }

        @Test
        @DisplayName("pris en connaissance une fois : la première date reste")
        void priseDeConnaissance() {
            AvisDAffectation nouveau = avis("inf.a", "Absence", "pilote");
            assertThat(nouveau.estPrisEnConnaissance()).isFalse();

            AvisDAffectation lu = nouveau.prendreConnaissance(MIDI.plusSeconds(60));

            assertThat(lu.prisEnConnaissanceLe()).contains(MIDI.plusSeconds(60));
            assertThat(lu.prendreConnaissance(MIDI.plusSeconds(120))).isSameAs(lu);
            assertThat(AvisDAffectation.Nature.RETIREE.enClair()).contains("retirée");
        }

        @Test
        @DisplayName("un avis nomme son intervention, l'intervenant, l'auteur et dit pourquoi")
        void exigences() {
            assertThatThrownBy(() -> new AvisDAffectation(null, ICI, "inf.a", occurrence(1), MIDI,
                    AvisDAffectation.Nature.CONFIEE, "m", "p", MIDI, Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new AvisDAffectation(UUID.randomUUID(), null, "inf.a", occurrence(1), MIDI,
                    AvisDAffectation.Nature.CONFIEE, "m", "p", MIDI, Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new AvisDAffectation(UUID.randomUUID(), ICI, "inf.a", null, MIDI,
                    AvisDAffectation.Nature.CONFIEE, "m", "p", MIDI, Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new AvisDAffectation(UUID.randomUUID(), ICI, "inf.a", occurrence(1), null,
                    AvisDAffectation.Nature.CONFIEE, "m", "p", MIDI, Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new AvisDAffectation(UUID.randomUUID(), ICI, "inf.a", occurrence(1), MIDI,
                    null, "m", "p", MIDI, Optional.empty())).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new AvisDAffectation(UUID.randomUUID(), ICI, "inf.a", occurrence(1), MIDI,
                    AvisDAffectation.Nature.CONFIEE, "m", "p", null, Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> avis(null, "m", "p")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> avis(" ", "m", "p")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> avis("inf.a", "m", null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> avis("inf.a", "m", " ")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> avis("inf.a", null, "p")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> avis("inf.a", " ", "p")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> avis("inf.a", "x".repeat(601), "p")).isInstanceOf(RegleMetierViolee.class);
            assertThat(avis("inf.a", "x".repeat(600), "p").motif()).hasSize(600);
        }
    }
}
