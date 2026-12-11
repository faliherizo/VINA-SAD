package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.servicerendu.DepotServicesRendus;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;

/** Contrat du dépôt JPA des services rendus sur SQL Server réel (ADR-0229). */
@DisplayName("Dépôt JPA des services rendus sur SQL Server : contrat commun aux SGBD")
class DepotServicesRendusJpaSurSqlServerTest extends ContratJpaSurSqlServer
        implements ContratDuDepotDesServicesRendus {

    @Autowired private DepotServicesRendus services;

    @Override
    public DepotServicesRendus depotDesServicesRendus() {
        return services;
    }
}
