package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.application.doubles.RoutesEnMemoire;
import ca.vinaitsolution.telesoin.domain.route.MatriceDeDeplacements;
import ca.vinaitsolution.telesoin.domain.route.TraceDeRoute;
import org.junit.jupiter.api.DisplayName;

/** Le double à vol d'oiseau tient le contrat du moteur d'itinéraires (ADR-0104). */
@DisplayName("Moteur d'itinéraires en mémoire — contrat (ADR-0104)")
class ItinerairesEnMemoireTest extends ContratDuMoteurDItineraires {

    private final RoutesEnMemoire.Itineraires moteur = new RoutesEnMemoire.Itineraires();

    @Override
    protected MatriceDeDeplacements.Calcul matrices() {
        return moteur;
    }

    @Override
    protected TraceDeRoute.Calcul traces() {
        return moteur;
    }
}
