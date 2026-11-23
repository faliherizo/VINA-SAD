package ca.vinaitsolution.telesoin.domain.bdd.planification;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.horaire.Annulation;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.planification.AnomaliesDePlanification;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import ca.vinaitsolution.telesoin.domain.planification.Participant;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Étapes des anomalies de planification signalées aux responsables (critère 6.7, US-428, ADR-0072). */
public class EtapesDesAnomaliesDePlanification {

    private static final LocalDate MARDI = LocalDate.of(2026, 11, 24);
    private static final ZoneId FUSEAU = ZoneId.of("America/Toronto");
    private static final Instant AVANT = Instant.parse("2026-11-23T15:00:00Z");

    private final List<OccurrenceDIntervention> occurrences = new ArrayList<>();
    private List<AnomaliesDePlanification.Anomalie> anomalies;

    private OccurrenceDIntervention occurrence(String debut, String fin, List<String> intervenants) {
        return new OccurrenceDIntervention(new UUID(67, occurrences.size() + 1L), UUID.randomUUID(),
                new IdentifiantEtablissement("SQ-CN"), new IdentifiantEquipe(new UUID(8, 1)), Optional.empty(), MARDI,
                new Intervalle(MARDI.atTime(LocalTime.parse(debut)).atZone(FUSEAU).toInstant(),
                        MARDI.atTime(LocalTime.parse(fin)).atZone(FUSEAU).toInstant()), false, null,
                intervenants.stream().map(qui -> new Participant(qui, "pilote", AVANT, null, List.of())).toList());
    }

    @Etantdonné("une intervention prévue de {string} à {string} sans intervenant")
    public void sansIntervenant(String debut, String fin) {
        occurrences.add(occurrence(debut, fin, List.of()));
    }

    @Etantdonné("une intervention prévue de {string} à {string} tenue par {string}")
    public void tenue(String debut, String fin, String intervenant) {
        occurrences.add(occurrence(debut, fin, List.of(intervenant)));
    }

    @Etantdonné("une intervention annulée de {string} à {string} sans intervenant")
    public void annulee(String debut, String fin) {
        occurrences.add(occurrence(debut, fin, List.of()).annuler(new Annulation("pilote", AVANT, "Hospitalisation")));
    }

    @Quand("les anomalies sont relevées")
    public void relever() {
        anomalies = AnomaliesDePlanification.detecter(occurrences);
    }

    @Alors("l'anomalie relevée est {string}")
    public void anomalie(String enClair) {
        assertThat(anomalies).singleElement().satisfies(une -> assertThat(une.nature().enClair()).isEqualTo(enClair));
    }

    @Alors("elle nomme {string} et la première intervention")
    public void nomme(String intervenant) {
        assertThat(anomalies.getFirst().intervenant()).contains(intervenant);
        assertThat(anomalies.getFirst().autre()).contains(occurrences.getFirst().identifiant());
    }

    @Alors("aucune anomalie n'est relevée")
    public void aucune() {
        assertThat(anomalies).isEmpty();
    }
}
