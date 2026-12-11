package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.travaux.DepotFenetresDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.RegistreDesAvisDeTravaux;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;

/** Contrat des dépôts JPA des travaux planifiés sur SQL Server réel (ADR-0229). */
@DisplayName("Dépôts JPA des travaux planifiés sur SQL Server : contrat commun aux SGBD")
class TravauxPlanifiesJpaSurSqlServerTest extends ContratJpaSurSqlServer
        implements ContratDesTravauxPlanifies {

    @Autowired private DepotFenetresDeTravaux fenetres;

    @Override
    public DepotFenetresDeTravaux depotDesFenetres() {
        return fenetres;
    }

    @Autowired private RegistreDesAvisDeTravaux avis;

    @Override
    public RegistreDesAvisDeTravaux registreDesAvis() {
        return avis;
    }
}
