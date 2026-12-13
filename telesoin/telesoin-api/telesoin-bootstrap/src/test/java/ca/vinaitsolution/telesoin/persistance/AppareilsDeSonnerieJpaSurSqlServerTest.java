package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.communication.sonnerie.DepotAppareilsDeSonnerie;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;

/** Contrat du dépôt des appareils de sonnerie sur SQL Server réel (US-634, ADR-0251, Liquibase 390 / 391). */
@DisplayName("Appareils de sonnerie sur SQL Server : contrat commun aux SGBD (US-634)")
class AppareilsDeSonnerieJpaSurSqlServerTest extends ContratJpaSurSqlServer implements ContratDesAppareilsDeSonnerie {

    @Autowired private DepotAppareilsDeSonnerie depotDesAppareils;

    @Override
    public DepotAppareilsDeSonnerie depotDesAppareils() {
        return depotDesAppareils;
    }
}
