package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.planification.LireUneOccurrence;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Le point d'entrée d'une occurrence de l'agenda transmet l'identifiant tel quel (US-575, Q-E01-2). */
@DisplayName("Point d'entrée d'une occurrence de l'agenda (US-575, Q-E01-2)")
class OccurrenceDeLAgendaControllerTest {

    @Test
    @DisplayName("l'identifiant de l'adresse part tel quel, sous le contexte de la session")
    void occurrence() {
        LireUneOccurrence lire = mock(LireUneOccurrence.class);
        FournisseurContexte fournisseur = mock(FournisseurContexte.class);
        HttpServletRequest requete = mock(HttpServletRequest.class);
        ContexteAutorisation contexte = new ContexteAutorisation("pilote", IdentifiantEtablissement.capitaleNationale(),
                Set.of(), Set.of());
        VuesDeLaPlanification.VueOccurrence vue = mock(VuesDeLaPlanification.VueOccurrence.class);
        when(fournisseur.depuis(requete)).thenReturn(contexte);
        when(lire.lire(contexte, "o-1")).thenReturn(vue);

        assertThat(new OccurrenceDeLAgendaController(lire, fournisseur).occurrenceDeLAgenda(requete, "o-1"))
                .isSameAs(vue);
    }

    @Test
    @DisplayName("ses déplacements partent sous le même contexte, pour le même identifiant (ADR-0184)")
    void deplacements() {
        LireUneOccurrence lire = mock(LireUneOccurrence.class);
        FournisseurContexte fournisseur = mock(FournisseurContexte.class);
        HttpServletRequest requete = mock(HttpServletRequest.class);
        ContexteAutorisation contexte = new ContexteAutorisation("pilote", IdentifiantEtablissement.capitaleNationale(),
                Set.of(), Set.of());
        List<VuesDeLaPlanification.VueDeplacementConsigne> vues = List.of(new VuesDeLaPlanification
                .VueDeplacementConsigne("2026-11-24 09:00–09:45", "2026-11-24 18:00–18:45", "pilote",
                "2026-11-23 08:00", "À la demande de l'usagère", false, List.of()));
        when(fournisseur.depuis(requete)).thenReturn(contexte);
        when(lire.deplacements(contexte, "o-1")).thenReturn(vues);

        assertThat(new OccurrenceDeLAgendaController(lire, fournisseur).deplacements(requete, "o-1")).isSameAs(vues);
    }
}
