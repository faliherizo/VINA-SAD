package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.organisation.DepotPortsDAttache;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;

/** Contrat du dépôt JPA des ports d'attache sur PostgreSQL réel (ADR-0229). */
@DisplayName("Dépôt JPA des ports d'attache sur PostgreSQL : contrat commun aux SGBD")
class DepotPortsDAttacheJpaSurPostgresTest extends ContratJpaSurPostgres implements ContratDuDepotDesPortsDAttache {

    @Autowired private DepotPortsDAttache depot;

    @Override
    public DepotPortsDAttache depotDesPortsDAttache() {
        return depot;
    }
}
