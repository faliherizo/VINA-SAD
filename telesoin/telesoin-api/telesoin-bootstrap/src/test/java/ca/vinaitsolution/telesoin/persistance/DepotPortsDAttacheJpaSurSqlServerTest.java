package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.organisation.DepotPortsDAttache;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;

/** Contrat du dépôt JPA des ports d'attache sur SQL Server réel (ADR-0229). */
@DisplayName("Dépôt JPA des ports d'attache sur SQL Server : contrat commun aux SGBD")
class DepotPortsDAttacheJpaSurSqlServerTest extends ContratJpaSurSqlServer implements ContratDuDepotDesPortsDAttache {

    @Autowired private DepotPortsDAttache depot;

    @Override
    public DepotPortsDAttache depotDesPortsDAttache() {
        return depot;
    }
}
