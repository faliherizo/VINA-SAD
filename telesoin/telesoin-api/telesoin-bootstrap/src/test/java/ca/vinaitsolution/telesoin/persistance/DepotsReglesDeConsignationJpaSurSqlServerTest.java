package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.exercice.DepotReglesDeConsignation;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;

/** Contrat des dépôts JPA des règles de consignation, sur SQL Server réel (US-609-h2, ADR-0229). */
@DisplayName("Dépôts JPA des règles de consignation sur SQL Server : contrat commun aux SGBD")
class DepotsReglesDeConsignationJpaSurSqlServerTest extends ContratJpaSurSqlServer
        implements ContratDesReglesDeConsignation {

    @Autowired private DepotReglesDeConsignation depotDesReglesDeConsignation;

    @Override
    public DepotReglesDeConsignation depotDesReglesDeConsignation() {
        return depotDesReglesDeConsignation;
    }
}
