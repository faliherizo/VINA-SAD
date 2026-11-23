package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.planification.SignalerLesAnomaliesDePlanification;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Le point d'entrée des anomalies de planification transmet l'équipe et la période telles quelles (ADR-0072). */
@DisplayName("Point d'entrée des anomalies de planification (critère 6.7, ADR-0072)")
class AnomaliesDePlanificationControllerTest {

    @Test
    @DisplayName("la période part telle quelle, bornes facultatives comprises")
    void anomalies() {
        SignalerLesAnomaliesDePlanification signaler = mock(SignalerLesAnomaliesDePlanification.class);
        FournisseurContexte fournisseur = mock(FournisseurContexte.class);
        HttpServletRequest requete = mock(HttpServletRequest.class);
        ContexteAutorisation contexte = new ContexteAutorisation("pilote", IdentifiantEtablissement.capitaleNationale(),
                Set.of(), Set.of());
        UUID equipe = UUID.randomUUID();
        LocalDate mardi = LocalDate.of(2026, 11, 24);
        SignalerLesAnomaliesDePlanification.VueAnomalies vue = mock(SignalerLesAnomaliesDePlanification.VueAnomalies.class);
        when(fournisseur.depuis(requete)).thenReturn(contexte);
        when(signaler.anomalies(contexte, equipe, mardi, null)).thenReturn(vue);

        assertThat(new AnomaliesDePlanificationController(signaler, fournisseur).anomalies(requete, equipe, mardi, null))
                .isSameAs(vue);
    }
}
