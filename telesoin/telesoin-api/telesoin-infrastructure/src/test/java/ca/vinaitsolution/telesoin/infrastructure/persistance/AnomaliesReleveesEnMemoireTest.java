package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.application.doubles.AnomaliesReleveesEnMemoire;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.planification.DepotAnomaliesRelevees;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;

/** Le double en mémoire des anomalies relevées tient le même contrat que PostgreSQL (ADR-0117). */
@DisplayName("Anomalies relevées en mémoire : contrat du port (ADR-0117)")
class AnomaliesReleveesEnMemoireTest extends ContratDesAnomaliesRelevees {

    private final AnomaliesReleveesEnMemoire depot = new AnomaliesReleveesEnMemoire();

    @Override
    protected DepotAnomaliesRelevees depot() {
        return depot;
    }

    @Override
    protected ContexteAutorisation contexte() {
        return ContexteAutorisation.systeme(IdentifiantEtablissement.capitaleNationale());
    }

    @Override
    protected IdentifiantEquipe equipe() {
        return new IdentifiantEquipe(UUID.randomUUID());
    }
}
