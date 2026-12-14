package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.communication.DepotCommunication;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;

/** Contrat du compte de non-lus de la messagerie sur Oracle réel (US-633). */
@DisplayName("Non-lus de l'autre côté du fil sur Oracle : contrat commun aux SGBD")
class DepotMessagesDeLAutreCoteJpaSurOracleTest extends ContratJpaSurOracle implements ContratDesMessagesDeLAutreCote {

    @Autowired private DepotCommunication depot;

    @Override
    public DepotCommunication depotDeLaMessagerie() {
        return depot;
    }
}
