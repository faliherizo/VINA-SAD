package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.exercice.DepotReglesDeConsignation;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;

/** Contrat des dépôts JPA des règles de consignation, sur PostgreSQL réel (US-609-h2, ADR-0229). */
@DisplayName("Dépôts JPA des règles de consignation sur PostgreSQL : contrat commun aux SGBD")
class DepotsReglesDeConsignationJpaSurPostgresTest extends ContratJpaSurPostgres
        implements ContratDesReglesDeConsignation {

    @Autowired private DepotReglesDeConsignation depotDesReglesDeConsignation;

    @Override
    public DepotReglesDeConsignation depotDesReglesDeConsignation() {
        return depotDesReglesDeConsignation;
    }
}
