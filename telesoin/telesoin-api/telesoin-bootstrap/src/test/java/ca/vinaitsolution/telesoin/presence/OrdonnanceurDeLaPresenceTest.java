package ca.vinaitsolution.telesoin.presence;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import ca.vinaitsolution.telesoin.OrdonnanceurDeLaPresence;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.RegistreDePresenceEnBase;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.RegistreDePresenceEnMemoire;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Renouvellement de la présence partagée (ADR-0191)")
class OrdonnanceurDeLaPresenceTest {

    @Test
    @DisplayName("renouvelle et, à l'arrêt, efface les connexions de l'instance quand la présence est partagée")
    void partagee() {
        RegistreDePresenceEnBase registre = mock(RegistreDePresenceEnBase.class);
        OrdonnanceurDeLaPresence ordonnanceur = new OrdonnanceurDeLaPresence(registre);
        ordonnanceur.renouveler();
        ordonnanceur.oublierCetteInstance();
        verify(registre).renouveler();
        verify(registre).oublierCetteInstance();
        verifyNoMoreInteractions(registre);
    }

    @Test
    @DisplayName("sans effet quand la présence est en mémoire (une instance seule)")
    void enMemoire() {
        OrdonnanceurDeLaPresence ordonnanceur = new OrdonnanceurDeLaPresence(new RegistreDePresenceEnMemoire());
        ordonnanceur.renouveler();
        ordonnanceur.oublierCetteInstance();
    }
}
