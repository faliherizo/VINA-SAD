package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.planification.SuivreLaRouteExecutee;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Le point d'entrée de la route exécutée transmet la lecture et la justification telles quelles (ADR-0070). */
@DisplayName("Point d'entrée de la route exécutée (critère 6.6, ADR-0070)")
class RouteExecuteeControllerTest {

    private final SuivreLaRouteExecutee suivre = mock(SuivreLaRouteExecutee.class);
    private final FournisseurContexte fournisseur = mock(FournisseurContexte.class);
    private final RouteExecuteeController controleur = new RouteExecuteeController(suivre, fournisseur);
    private final HttpServletRequest requete = mock(HttpServletRequest.class);
    private final ContexteAutorisation contexte = new ContexteAutorisation("pilote",
            IdentifiantEtablissement.capitaleNationale(), Set.of(), Set.of());

    @Test
    @DisplayName("la route exécutée se lit pour un jour; une justification part avec sa visite, son motif et sa précision")
    void lireEtJustifier() {
        UUID equipe = UUID.randomUUID();
        UUID visite = UUID.randomUUID();
        UUID motif = UUID.randomUUID();
        LocalDate jour = LocalDate.of(2026, 11, 24);
        SuivreLaRouteExecutee.VueExecution vue = mock(SuivreLaRouteExecutee.VueExecution.class);
        SuivreLaRouteExecutee.VueExecution apres = mock(SuivreLaRouteExecutee.VueExecution.class);
        when(fournisseur.depuis(requete)).thenReturn(contexte);
        when(suivre.executee(contexte, equipe, jour)).thenReturn(vue);
        when(suivre.justifier(contexte, equipe, new SuivreLaRouteExecutee.CommandeJustification(jour, visite, motif,
                "Pont fermé"))).thenReturn(apres);

        assertThat(controleur.executee(requete, equipe, jour)).isSameAs(vue);
        assertThat(controleur.justifier(requete, equipe, new RouteExecuteeController.DemandeJustification(jour, visite,
                motif, "Pont fermé"))).isSameAs(apres);
    }
}
