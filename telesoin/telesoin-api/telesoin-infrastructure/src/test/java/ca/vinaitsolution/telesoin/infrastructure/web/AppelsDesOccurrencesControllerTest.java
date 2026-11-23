package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.servicerendu.RelierLesAppels;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Le point d'entrée des appels d'une occurrence transmet la lecture et la liaison telles quelles (ADR-0074). */
@DisplayName("Point d'entrée des appels d'une occurrence (critère 5.8, ADR-0074)")
class AppelsDesOccurrencesControllerTest {

    @Test
    @DisplayName("la lecture et la liaison partent avec l'occurrence et l'appel")
    void lireEtRelier() {
        RelierLesAppels relier = mock(RelierLesAppels.class);
        FournisseurContexte fournisseur = mock(FournisseurContexte.class);
        HttpServletRequest requete = mock(HttpServletRequest.class);
        ContexteAutorisation contexte = new ContexteAutorisation("inf.a", IdentifiantEtablissement.capitaleNationale(),
                Set.of(), Set.of());
        UUID appel = UUID.randomUUID();
        RelierLesAppels.VueAppelsDeLOccurrence vue = mock(RelierLesAppels.VueAppelsDeLOccurrence.class);
        RelierLesAppels.VueAppelsDeLOccurrence apres = mock(RelierLesAppels.VueAppelsDeLOccurrence.class);
        when(fournisseur.depuis(requete)).thenReturn(contexte);
        when(relier.appels(contexte, "o-1")).thenReturn(vue);
        when(relier.relier(contexte, "o-1", appel)).thenReturn(apres);
        AppelsDesOccurrencesController controleur = new AppelsDesOccurrencesController(relier, fournisseur);

        assertThat(controleur.appels(requete, "o-1")).isSameAs(vue);
        assertThat(controleur.relier(requete, "o-1", new AppelsDesOccurrencesController.DemandeLiaison(appel)))
                .isSameAs(apres);
    }
}
