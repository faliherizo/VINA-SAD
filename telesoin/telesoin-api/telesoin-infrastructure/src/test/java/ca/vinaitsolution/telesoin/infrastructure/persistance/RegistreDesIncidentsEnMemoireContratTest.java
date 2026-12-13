package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.application.incident.RegistreDesIncidentsEnMemoire;
import ca.vinaitsolution.telesoin.domain.incident.JournalDesSignauxDAlerte;
import ca.vinaitsolution.telesoin.domain.incident.SourceDIncidents;
import org.junit.jupiter.api.DisplayName;

/** Le double en mémoire du registre des incidents, soumis au contrat du registre JPA (ADR-0100, ADR-0229). */
@DisplayName("Registre des incidents en mémoire — contrat (ADR-0100)")
class RegistreDesIncidentsEnMemoireContratTest extends ContratDuRegistreDesIncidents {

    private final RegistreDesIncidentsEnMemoire registre = new RegistreDesIncidentsEnMemoire();

    @Override
    protected JournalDesSignauxDAlerte journal() {
        return registre;
    }

    @Override
    protected SourceDIncidents source() {
        return registre;
    }
}
