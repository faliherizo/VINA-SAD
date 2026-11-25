package ca.vinaitsolution.telesoin.domain.planification;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.horaire.Annulation;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.planification.AnomaliesDePlanification.Anomalie;
import ca.vinaitsolution.telesoin.domain.planification.AnomaliesDePlanification.Nature;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.assertj.core.groups.Tuple;

/** Critère 6.7 (ADR-0072) : les anomalies de planification à signaler aux responsables. */
@DisplayName("Anomalies de planification (critère 6.7)")
class AnomaliesDePlanificationTest {

    private static final Instant NEUF_HEURES = Instant.parse("2026-11-24T14:00:00Z");
    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("SQ-CN");
    private static final IdentifiantEquipe SAD = new IdentifiantEquipe(new UUID(8, 1));

    private static OccurrenceDIntervention occurrence(int rang, int debutEnMinutes, int duree, String... intervenants) {
        Instant debut = NEUF_HEURES.plus(Duration.ofMinutes(debutEnMinutes));
        return new OccurrenceDIntervention(new UUID(67, rang), UUID.randomUUID(), ICI, SAD, Optional.empty(),
                LocalDate.of(2026, 11, 24), new Intervalle(debut, debut.plus(Duration.ofMinutes(duree))), false, null,
                Arrays.stream(intervenants).map(qui -> new Participant(qui, "pilote", NEUF_HEURES, null, List.of()))
                        .toList());
    }

    @Test
    @DisplayName("non assignée, chevauchement dit une fois par intervenant; une annulée ou suspendue ne compte pas")
    void detecter() {
        OccurrenceDIntervention libre = occurrence(1, 0, 45);
        OccurrenceDIntervention premiere = occurrence(2, 0, 60, "inf.a");
        OccurrenceDIntervention chevauchante = occurrence(3, 30, 60, "inf.a", "inf.b");
        OccurrenceDIntervention ensuite = occurrence(4, 120, 30, "inf.a");
        OccurrenceDIntervention annulee = occurrence(5, 10, 60, "inf.a").annuler(new Annulation("p", NEUF_HEURES, "m"));
        OccurrenceDIntervention suspendue = occurrence(6, 0, 30).suspendre(UUID.randomUUID());
        OccurrenceDIntervention aussiB = occurrence(7, 40, 30, "inf.b");

        List<Anomalie> anomalies = AnomaliesDePlanification.detecter(List.of(ensuite, chevauchante, libre, premiere,
                annulee, suspendue, aussiB));

        assertThat(anomalies).extracting(Anomalie::occurrence, Anomalie::nature, Anomalie::intervenant,
                Anomalie::autre).containsExactly(
                Tuple.tuple(libre.identifiant(), Nature.NON_ASSIGNEE, Optional.empty(), Optional.empty()),
                Tuple.tuple(chevauchante.identifiant(), Nature.CHEVAUCHEMENT, Optional.of("inf.a"),
                        Optional.of(premiere.identifiant())),
                Tuple.tuple(aussiB.identifiant(), Nature.CHEVAUCHEMENT, Optional.of("inf.b"),
                        Optional.of(chevauchante.identifiant())));
        assertThat(AnomaliesDePlanification.detecter(List.of())).isEmpty();
    }

    @Test
    @DisplayName("chaque nature se dit en clair; une anomalie sans intervenant ni autre occurrence les tient vides")
    void enClair() {
        assertThat(Nature.NON_ASSIGNEE.enClair()).startsWith("Intervention prévue");
        assertThat(Nature.CHEVAUCHEMENT.enClair()).contains("chevauchent");
        assertThat(Nature.IMPOSSIBLE_A_PLACER.enClair()).startsWith("Aucune route");
        Anomalie anomalie = new Anomalie(new UUID(1, 1), Nature.IMPOSSIBLE_A_PLACER, null, null);
        assertThat(anomalie.intervenant()).isEmpty();
        assertThat(anomalie.autre()).isEmpty();
    }

    @Test
    @DisplayName("ADR-0109 : l'empreinte d'une anomalie est stable d'un passage à l'autre et distingue nature, "
            + "intervenant et autre occurrence")
    void empreinte() {
        UUID occurrence = new UUID(1, 1);
        Anomalie libre = new Anomalie(occurrence, Nature.NON_ASSIGNEE, null, null);
        Anomalie chezA = new Anomalie(occurrence, Nature.CHEVAUCHEMENT, Optional.of("inf.a"), Optional.of(new UUID(1, 2)));

        assertThat(libre.empreinte()).isEqualTo(new Anomalie(occurrence, Nature.NON_ASSIGNEE, Optional.empty(),
                Optional.empty()).empreinte()).hasSize(36);
        assertThat(java.util.Set.of(libre.empreinte(), chezA.empreinte(),
                new Anomalie(occurrence, Nature.CHEVAUCHEMENT, Optional.of("inf.b"), Optional.of(new UUID(1, 2)))
                        .empreinte(),
                new Anomalie(occurrence, Nature.CHEVAUCHEMENT, Optional.of("inf.a"), Optional.of(new UUID(1, 3)))
                        .empreinte(),
                new Anomalie(new UUID(1, 9), Nature.NON_ASSIGNEE, null, null).empreinte())).hasSize(5);
    }
}
