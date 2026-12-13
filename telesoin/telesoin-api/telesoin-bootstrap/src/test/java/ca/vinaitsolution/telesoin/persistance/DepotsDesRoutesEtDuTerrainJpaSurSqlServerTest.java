package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.route.DepotLieux;
import ca.vinaitsolution.telesoin.domain.route.DepotRoutes;
import ca.vinaitsolution.telesoin.domain.route.DepotTracesExecutees;
import ca.vinaitsolution.telesoin.domain.route.DepotTracesReconstituees;
import ca.vinaitsolution.telesoin.domain.servicerendu.DepotLiensDeConsultation;
import ca.vinaitsolution.telesoin.domain.tournee.DepotConflitsDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.DepotOperationsDeTerrain;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Contrat des dépôts JPA des routes et du terrain, sur SQL Server réel (US-609-h5, ADR-0229) : versions de plans,
 * verrous, tracés reconstitués et exécutés, lieux, liens de consultation, saisies de terrain et réconciliation, chaque
 * appel sous la portée de l'établissement qu'il vise.
 */
@DisplayName("Dépôts JPA des routes et du terrain sur SQL Server : contrat commun aux SGBD")
class DepotsDesRoutesEtDuTerrainJpaSurSqlServerTest extends ContratJpaSurSqlServer
        implements ContratDesRoutesEtDuTerrain {

    @Autowired private DepotRoutes routes;
    @Autowired private DepotTracesReconstituees reconstitues;
    @Autowired private DepotTracesExecutees executes;
    @Autowired private DepotLieux lieux;
    @Autowired private DepotLiensDeConsultation liens;
    @Autowired private DepotOperationsDeTerrain operations;
    @Autowired private DepotConflitsDeTerrain conflits;

    @Override
    public DepotRoutes depotDesRoutes() {
        return routes;
    }

    @Override
    public DepotTracesReconstituees depotDesTracesReconstituees() {
        return reconstitues;
    }

    @Override
    public DepotTracesExecutees depotDesTracesExecutees() {
        return executes;
    }

    @Override
    public DepotLieux depotDesLieux() {
        return lieux;
    }

    @Override
    public DepotLiensDeConsultation depotDesLiens() {
        return liens;
    }

    @Override
    public DepotOperationsDeTerrain depotDesOperations() {
        return operations;
    }

    @Override
    public DepotConflitsDeTerrain depotDesConflits() {
        return conflits;
    }
}
