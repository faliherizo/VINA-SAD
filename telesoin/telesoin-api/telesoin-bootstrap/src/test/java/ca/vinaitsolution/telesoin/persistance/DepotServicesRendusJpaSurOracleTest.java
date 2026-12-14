package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.servicerendu.DepotServicesRendus;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;

/** Contrat du dépôt JPA des services rendus sur Oracle réel (ADR-0229). */
@DisplayName("Dépôt JPA des services rendus sur Oracle : contrat commun aux SGBD")
class DepotServicesRendusJpaSurOracleTest extends ContratJpaSurOracle
        implements ContratDuDepotDesServicesRendus {

    @Autowired private DepotServicesRendus services;

    @Override
    public DepotServicesRendus depotDesServicesRendus() {
        return services;
    }
}
