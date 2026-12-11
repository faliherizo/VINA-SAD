package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.demande.DepotListesDAttente;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;

/** Contrat du dépôt JPA des listes d'attente sur PostgreSQL réel (ADR-0229). */
@DisplayName("Dépôt JPA des listes d'attente sur PostgreSQL : contrat commun aux SGBD")
class DepotListesDAttenteJpaSurPostgresTest extends ContratJpaSurPostgres implements ContratDuDepotDesListesDAttente {

    @Autowired private DepotListesDAttente depot;

    @Override
    public DepotListesDAttente depotDesListesDAttente() {
        return depot;
    }
}
