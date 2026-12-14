package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.tache.DepotTaches;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;

/** Contrat des tâches à voir sur Oracle réel (US-632). */
@DisplayName("Tâches à voir sur Oracle : contrat commun aux SGBD")
class DepotTachesAVoirJpaSurOracleTest extends ContratJpaSurOracle implements ContratDesTachesAVoir {

    @Autowired private DepotTaches depot;

    @Override
    public DepotTaches depotDesTaches() {
        return depot;
    }
}
