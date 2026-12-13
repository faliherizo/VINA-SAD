package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.usager.DepotFichesUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotHistoriqueDeLaFiche;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;

/** Contrat des dépôts JPA de la fiche usager et de son historique, sur SQL Server réel (US-609-h3, ADR-0229). */
@DisplayName("Dépôts JPA de la fiche usager et de son historique sur SQL Server : contrat commun aux SGBD")
class DepotsFicheUsagerJpaSurSqlServerTest extends ContratJpaSurSqlServer implements ContratDeLaFicheUsager {

    @Autowired private DepotFichesUsager depotDesFichesUsager;
    @Autowired private DepotHistoriqueDeLaFiche depotDeLHistoriqueDeLaFiche;

    @Override
    public DepotFichesUsager depotDesFichesUsager() {
        return depotDesFichesUsager;
    }

    @Override
    public DepotHistoriqueDeLaFiche depotDeLHistoriqueDeLaFiche() {
        return depotDeLHistoriqueDeLaFiche;
    }
}
