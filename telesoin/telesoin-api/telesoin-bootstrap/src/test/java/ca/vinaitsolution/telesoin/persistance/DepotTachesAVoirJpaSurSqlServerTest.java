package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.tache.DepotTaches;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;

/** Contrat des tâches à voir sur SQL Server réel (US-632). */
@DisplayName("Tâches à voir sur SQL Server : contrat commun aux SGBD")
class DepotTachesAVoirJpaSurSqlServerTest extends ContratJpaSurSqlServer implements ContratDesTachesAVoir {

    @Autowired private DepotTaches depot;

    @Override
    public DepotTaches depotDesTaches() {
        return depot;
    }
}
