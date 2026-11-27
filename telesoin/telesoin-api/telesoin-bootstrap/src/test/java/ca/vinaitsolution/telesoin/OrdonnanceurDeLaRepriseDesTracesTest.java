package ca.vinaitsolution.telesoin;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.planification.ReconstituerLesTraces;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Ordonnanceur de la reprise des tracés : il délègue chaque passage au cas d'utilisation, éprouvé par ses essais. */
@DisplayName("Ordonnanceur de la reprise des tracés (ADR-0144)")
class OrdonnanceurDeLaRepriseDesTracesTest {

    @Test
    @DisplayName("chaque passage reprend, qu'il ait reconstitué des tracés ou non")
    void delegation() {
        ReconstituerLesTraces reprise = mock(ReconstituerLesTraces.class);
        when(reprise.pourLOrdonnanceur()).thenReturn(3, 0);
        OrdonnanceurDeLaRepriseDesTraces ordonnanceur = new OrdonnanceurDeLaRepriseDesTraces(reprise);

        ordonnanceur.reprendreLesTraces();
        ordonnanceur.reprendreLesTraces();

        verify(reprise, times(2)).pourLOrdonnanceur();
    }
}
