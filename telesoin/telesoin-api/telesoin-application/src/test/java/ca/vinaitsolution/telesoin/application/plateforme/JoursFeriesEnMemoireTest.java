package ca.vinaitsolution.telesoin.application.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.JoursFeries;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotJoursFeries;
import org.junit.jupiter.api.DisplayName;

@DisplayName("Jours fériés en mémoire : contrat des ports (ADR-0192)")
class JoursFeriesEnMemoireTest extends ContratDuDepotDesJoursFeries {

    private final JoursFeriesEnMemoire joursFeries = new JoursFeriesEnMemoire();

    @Override
    protected DepotJoursFeries depot() {
        return joursFeries;
    }

    @Override
    protected JoursFeries lecture() {
        return joursFeries;
    }
}
