package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.application.servicerendu.CommandeConstat;
import ca.vinaitsolution.telesoin.application.servicerendu.ConfirmerLesServicesRendus;
import ca.vinaitsolution.telesoin.application.servicerendu.CorrigerLesServicesRendus;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueChoix;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueOccurrence;
import ca.vinaitsolution.telesoin.application.tournee.SaisieDeConfirmation;
import ca.vinaitsolution.telesoin.application.tournee.ServicesDeLaReconciliation;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.servicerendu.ModeDeConfirmation;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/**
 * Le versement d'une confirmation réconciliée (critère 6.9, ADR-0084) choisit le mécanisme que la personne peut
 * employer, et confirme ou corrige selon que le service l'a déjà été. La correction et la lecture sont éprouvées de
 * bout en bout par {@code TourneeSurPostgresTest}.
 */
@DisplayName("Adaptateurs de la réconciliation des saisies de terrain (critère 6.9, ADR-0084)")
class AdaptateursDeLaReconciliationTest {

    private static final ContexteAutorisation INTERVENANTE = new ContexteAutorisation("inf",
            IdentifiantEtablissement.capitaleNationale(), Set.of(), Set.of());

    private static VueOccurrence occurrence(List<String> mecanismes) {
        return new VueOccurrence("o-1", LocalDate.of(2027, 3, 1), LocalDateTime.of(2027, 3, 1, 9, 0),
                LocalDateTime.of(2027, 3, 1, 10, 0), "u-1", "e-1", null, "Domicile", 60, false, List.of("inf"),
                mecanismes, false, false, null, List.of(), new VueChoix(List.of(), List.of(), List.of(), List.of(),
                List.of(), List.of()), null);
    }

    @Test
    @DisplayName("l'intervenante assignée confirme elle-même un service que personne n'a confirmé, sans provenance")
    void confirmeParLIntervenante() {
        ConfirmerLesServicesRendus confirmer = mock(ConfirmerLesServicesRendus.class);
        CorrigerLesServicesRendus corriger = mock(CorrigerLesServicesRendus.class);
        UUID occurrence = UUID.randomUUID();
        when(confirmer.consulter(INTERVENANTE, occurrence.toString())).thenReturn(occurrence(List.of(
                ModeDeConfirmation.SAISIE_ADMINISTRATIVE.name(), ModeDeConfirmation.PAR_L_INTERVENANT.name())));
        ServicesDeLaReconciliation services = AdaptateursDeLaReconciliation.services(confirmer, corriger,
                mock(ConsulterLesReferentiels.class));

        services.verser(INTERVENANTE, occurrence, new SaisieDeConfirmation(UUID.randomUUID(), null, null, 50, null,
                "ok"), "Saisie hors ligne");

        ArgumentCaptor<CommandeConstat> constat = ArgumentCaptor.forClass(CommandeConstat.class);
        verify(confirmer).confirmer(eq(INTERVENANTE), eq(occurrence.toString()), constat.capture());
        assertThat(constat.getValue().mode()).isEqualTo(ModeDeConfirmation.PAR_L_INTERVENANT);
        assertThat(constat.getValue().provenance()).isNull();
        assertThat(constat.getValue().dureeMinutes()).isEqualTo(50);
        verify(corriger, never()).proposer(any(), any(), any());
    }

    @Test
    @DisplayName("sans mécanisme permis, rien n'est versé : la saisie s'écarte ou la tâche se confie")
    void sansMecanisme() {
        assertThat(AdaptateursDeLaReconciliation.mode(List.of(ModeDeConfirmation.SAISIE_ADMINISTRATIVE.name())))
                .isEqualTo(ModeDeConfirmation.SAISIE_ADMINISTRATIVE);
        assertThatThrownBy(() -> AdaptateursDeLaReconciliation.mode(List.of(
                ModeDeConfirmation.PAR_LE_PARTENAIRE.name()))).isInstanceOf(AccesRefuse.class)
                .hasMessageContaining("écartez la saisie");
    }
}
