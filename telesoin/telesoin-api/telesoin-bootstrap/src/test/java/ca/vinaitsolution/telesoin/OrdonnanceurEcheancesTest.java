package ca.vinaitsolution.telesoin;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.communication.NotifierLesMesuresManquees;
import ca.vinaitsolution.telesoin.application.communication.PasserUnAppel;
import ca.vinaitsolution.telesoin.application.mesure.EchoirOccurrencesAttendues;
import ca.vinaitsolution.telesoin.application.securite.DetecterLesEvenementsDeSecurite;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Ordonnanceur des échéances : il délègue chaque passage au cas d'utilisation correspondant.
 *
 * <p>Simulacres plutôt que doubles écrits à la main, et c'est une exception motivée : les cas
 * d'utilisation sont des classes concrètes à six dépendances, déjà éprouvés par leurs propres
 * essais; ce qui est vérifié ici est seulement la délégation, avec ou sans travail à signaler.
 */
@DisplayName("Ordonnanceur des échéances")
class OrdonnanceurEcheancesTest {

    private final EchoirOccurrencesAttendues echoir = mock(EchoirOccurrencesAttendues.class);
    private final PasserUnAppel appels = mock(PasserUnAppel.class);
    private final NotifierLesMesuresManquees notifier = mock(NotifierLesMesuresManquees.class);
    private final DetecterLesEvenementsDeSecurite securite = mock(DetecterLesEvenementsDeSecurite.class);
    private final OrdonnanceurEcheances ordonnanceur =
            new OrdonnanceurEcheances(echoir, appels, notifier, securite);

    @Test
    @DisplayName("chaque passage délègue au bon cas d'utilisation, qu'il y ait du travail ou non")
    void delegation() {
        when(echoir.executer()).thenReturn(3, 0);
        when(notifier.executer()).thenReturn(2, 0);
        when(appels.cloreLesAppelsSansReponse()).thenReturn(1, 0);
        when(appels.cloreLesConversationsAbandonnees()).thenReturn(1, 0);
        when(securite.executer()).thenReturn(2, 0);

        for (int passage = 0; passage < 2; passage++) {
            ordonnanceur.faireEchoirLesOccurrences();
            ordonnanceur.notifierLesMesuresManquees();
            ordonnanceur.cloreLesAppelsSansReponse();
            ordonnanceur.detecterLesEvenementsDeSecurite();
        }

        verify(echoir, org.mockito.Mockito.times(2)).executer();
        verify(notifier, org.mockito.Mockito.times(2)).executer();
        verify(appels, org.mockito.Mockito.times(2)).cloreLesAppelsSansReponse();
        verify(appels, org.mockito.Mockito.times(2)).cloreLesConversationsAbandonnees();
        verify(securite, org.mockito.Mockito.times(2)).executer();
    }
}
