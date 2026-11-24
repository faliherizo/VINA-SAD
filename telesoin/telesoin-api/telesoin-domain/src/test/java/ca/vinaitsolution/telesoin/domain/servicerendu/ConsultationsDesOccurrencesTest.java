package ca.vinaitsolution.telesoin.domain.servicerendu;

import static ca.vinaitsolution.telesoin.domain.servicerendu.ServiceRenduTest.USAGER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Critère 5.8 (ADR-0076) : la consultation consignée qui réalise une occurrence planifiée. */
@DisplayName("Consultations reliées aux occurrences (critère 5.8)")
class ConsultationsDesOccurrencesTest {

    private static final Instant DIX_HEURES = Instant.parse("2027-03-01T15:00:00Z");
    private static final LocalDate JOUR = LocalDate.of(2027, 3, 1);
    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("SQ-CN");

    private static OccurrencePrevue prevue(Optional<IdentifiantUsager> usager) {
        return new OccurrencePrevue(UUID.randomUUID(), UUID.randomUUID(), ICI, new IdentifiantEquipe(new UUID(8, 1)),
                usager, JOUR, new Intervalle(DIX_HEURES, DIX_HEURES.plusSeconds(1800)), false, Set.of("inf.a"),
                new IdentifiantValeur(new UUID(1, 1)), "Téléconsultation", Duration.ofMinutes(30), Optional.empty(),
                Optional.empty());
    }

    @Test
    @DisplayName("une consultation tenue nomme son moment et son auteur; un motif absent devient vide")
    void consultationTenue() {
        assertThat(new ConsultationTenue(UUID.randomUUID(), USAGER, DIX_HEURES, null, "inf.a").motif()).isEmpty();
        List<Runnable> invalides = List.of(
                () -> new ConsultationTenue(null, USAGER, DIX_HEURES, "m", "inf.a"),
                () -> new ConsultationTenue(UUID.randomUUID(), null, DIX_HEURES, "m", "inf.a"),
                () -> new ConsultationTenue(UUID.randomUUID(), USAGER, null, "m", "inf.a"),
                () -> new ConsultationTenue(UUID.randomUUID(), USAGER, DIX_HEURES, "m", null),
                () -> new ConsultationTenue(UUID.randomUUID(), USAGER, DIX_HEURES, "m", " "));
        invalides.forEach(invalide -> assertThatThrownBy(invalide::run).isInstanceOf(RegleMetierViolee.class));
    }

    @Test
    @DisplayName("une consultation réalise l'occurrence si elle a été tenue avec son usager, le jour même")
    void compatible() {
        ConsultationTenue avecLouise = new ConsultationTenue(UUID.randomUUID(), USAGER, DIX_HEURES, "Suivi", "inf.a");
        LienDeConsultation.exigerCompatible(prevue(Optional.of(USAGER)), avecLouise, JOUR);
        assertThatThrownBy(() -> LienDeConsultation.exigerCompatible(prevue(Optional.of(USAGER)), avecLouise,
                JOUR.plusDays(1))).hasMessageContaining("le jour de l'occurrence");
        assertThatThrownBy(() -> LienDeConsultation.exigerCompatible(prevue(Optional.empty()), avecLouise, JOUR))
                .hasMessageContaining("l'usager de l'occurrence");
        assertThatThrownBy(() -> LienDeConsultation.exigerCompatible(
                prevue(Optional.of(new IdentifiantUsager(UUID.randomUUID()))), avecLouise, JOUR))
                .hasMessageContaining("l'usager de l'occurrence");
    }

    @Test
    @DisplayName("un lien nomme son occurrence, sa consultation, son établissement, son auteur et sa date")
    void lien() {
        UUID occurrence = UUID.randomUUID();
        UUID consultation = UUID.randomUUID();
        assertThat(new LienDeConsultation(occurrence, consultation, ICI, "inf.a", DIX_HEURES).consultation())
                .isEqualTo(consultation);
        List<Runnable> invalides = List.of(
                () -> new LienDeConsultation(null, consultation, ICI, "inf.a", DIX_HEURES),
                () -> new LienDeConsultation(occurrence, null, ICI, "inf.a", DIX_HEURES),
                () -> new LienDeConsultation(occurrence, consultation, null, "inf.a", DIX_HEURES),
                () -> new LienDeConsultation(occurrence, consultation, ICI, null, DIX_HEURES),
                () -> new LienDeConsultation(occurrence, consultation, ICI, " ", DIX_HEURES),
                () -> new LienDeConsultation(occurrence, consultation, ICI, "inf.a", null));
        invalides.forEach(invalide -> assertThatThrownBy(invalide::run).isInstanceOf(RegleMetierViolee.class));
    }
}
