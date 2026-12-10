package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.tournee.RecueillirLaTraceExecutee;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.route.TraceExecutee;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Le point d'entrée du tracé de la route exécutée transmet les positions telles quelles (ADR-0207). */
@DisplayName("Point d'entrée du tracé de la route exécutée (critère 6.6, ADR-0207)")
class TraceDeTourneeControllerTest {

    private final RecueillirLaTraceExecutee recueillir = mock(RecueillirLaTraceExecutee.class);
    private final FournisseurContexte fournisseur = mock(FournisseurContexte.class);
    private final TraceDeTourneeController controleur = new TraceDeTourneeController(recueillir, fournisseur);
    private final HttpServletRequest requete = mock(HttpServletRequest.class);
    private final ContexteAutorisation contexte = new ContexteAutorisation("inf.a",
            IdentifiantEtablissement.capitaleNationale(), Set.of(), Set.of());

    @Test
    @DisplayName("chaque position part avec son instant, sa latitude, sa longitude et son incertitude")
    void recueillir() {
        Instant le = Instant.parse("2026-11-24T14:00:00Z");
        RecueillirLaTraceExecutee.VueRecueil vue = new RecueillirLaTraceExecutee.VueRecueil(1, 1);
        when(fournisseur.depuis(requete)).thenReturn(contexte);
        when(recueillir.recueillir(contexte, List.of(new TraceExecutee.Releve(le, 48.4489, -68.523, 12))))
                .thenReturn(vue);

        assertThat(controleur.recueillir(requete, new TraceDeTourneeController.LotDePositions(List.of(
                new TraceDeTourneeController.PositionDeLaTournee(le, 48.4489, -68.523, 12d))))).isSameAs(vue);
    }
}
