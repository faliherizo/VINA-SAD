package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.demande.DepotDemandes;
import ca.vinaitsolution.telesoin.domain.demande.DepotOrientations;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;

/** Contrat du dépôt JPA des orientations sur SQL Server réel (ADR-0229). */
@DisplayName("Dépôt JPA des orientations sur SQL Server : contrat commun aux SGBD")
class DepotOrientationsJpaSurSqlServerTest extends ContratJpaSurSqlServer
        implements ContratDuDepotDesOrientations {

    @Autowired private DepotOrientations orientations;

    @Override
    public DepotOrientations depotDesOrientations() {
        return orientations;
    }

    @Autowired private DepotDemandes demandes;

    @Override
    public DepotDemandes depotDesDemandes() {
        return demandes;
    }
}
