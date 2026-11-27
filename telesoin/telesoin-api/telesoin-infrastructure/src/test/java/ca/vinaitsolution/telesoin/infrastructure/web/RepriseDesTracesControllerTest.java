package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.planification.ReconstituerLesTraces;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Le point d'entrée de la reprise des tracés transmet le contexte au cas d'utilisation et rend son bilan. */
@DisplayName("Point d'entrée de la reprise des tracés (ADR-0144)")
class RepriseDesTracesControllerTest {

    @Test
    @DisplayName("un passage part avec le contexte de la personne; le bilan revient tel quel")
    void reprendre() {
        ReconstituerLesTraces reprise = mock(ReconstituerLesTraces.class);
        FournisseurContexte fournisseur = mock(FournisseurContexte.class);
        HttpServletRequest requete = mock(HttpServletRequest.class);
        ContexteAutorisation contexte = new ContexteAutorisation("exploitation",
                IdentifiantEtablissement.capitaleNationale(), Set.of(), Set.of());
        ReconstituerLesTraces.VueBilan bilan = new ReconstituerLesTraces.VueBilan("b", "EXPLOITATION", "TERMINEE",
                "2026-11-27T08:00:00Z", "2026-11-27T08:00:01Z", 2, 0, 1);
        when(fournisseur.depuis(requete)).thenReturn(contexte);
        when(reprise.reconstituer(contexte)).thenReturn(bilan);

        assertThat(new RepriseDesTracesController(reprise, fournisseur).reprendre(requete)).isSameAs(bilan);
    }
}
