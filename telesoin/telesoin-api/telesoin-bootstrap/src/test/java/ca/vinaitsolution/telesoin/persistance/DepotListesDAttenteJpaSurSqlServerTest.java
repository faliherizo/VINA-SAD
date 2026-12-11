package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.demande.DepotListesDAttente;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;

/** Contrat du dépôt JPA des listes d'attente sur SQL Server réel (ADR-0229). */
@DisplayName("Dépôt JPA des listes d'attente sur SQL Server : contrat commun aux SGBD")
class DepotListesDAttenteJpaSurSqlServerTest extends ContratJpaSurSqlServer implements ContratDuDepotDesListesDAttente {

    @Autowired private DepotListesDAttente depot;

    @Override
    public DepotListesDAttente depotDesListesDAttente() {
        return depot;
    }
}
