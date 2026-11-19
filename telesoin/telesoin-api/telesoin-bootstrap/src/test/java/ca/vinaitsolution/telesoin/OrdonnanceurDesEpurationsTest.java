package ca.vinaitsolution.telesoin;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.conservation.EpurerSelonLeCalendrier;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Ordonnanceur des épurations : il délègue chaque passage au cas d'utilisation, qui propose sans
 * détruire. Simulacre, comme pour l'ordonnanceur des échéances : seule la délégation est vérifiée ici,
 * le cas d'utilisation l'est par ses propres essais.
 */
@DisplayName("Ordonnanceur des épurations (ADR-0036)")
class OrdonnanceurDesEpurationsTest {

    @Test
    @DisplayName("chaque passage propose, qu'il y ait de l'échu ou non")
    void delegation() {
        EpurerSelonLeCalendrier epurer = mock(EpurerSelonLeCalendrier.class);
        when(epurer.proposerPourLOrdonnanceur()).thenReturn(2, 0);
        OrdonnanceurDesEpurations ordonnanceur = new OrdonnanceurDesEpurations(epurer);

        ordonnanceur.proposerLesEpurations();
        ordonnanceur.proposerLesEpurations();

        verify(epurer, times(2)).proposerPourLOrdonnanceur();
    }
}
