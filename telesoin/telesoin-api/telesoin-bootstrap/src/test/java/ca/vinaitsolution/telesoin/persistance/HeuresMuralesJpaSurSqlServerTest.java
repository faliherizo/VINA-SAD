package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.horaire.DepotHorairesTypes;
import ca.vinaitsolution.telesoin.domain.rappel.DepotReglageDesRappels;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Contrat des heures murales sur SQL Server réel (ADR-0252) : une heure du jour écrite
 * par JPA ou par SQL garde sa valeur, la JVM réglée sur le fuseau de service.
 */
@DisplayName("Heures murales sur SQL Server : contrat commun aux SGBD")
class HeuresMuralesJpaSurSqlServerTest extends ContratJpaSurSqlServer implements ContratDesHeuresMurales {

    @Autowired private DepotReglageDesRappels rappels;
    @Autowired private DepotHorairesTypes horaires;

    @Override
    public DepotReglageDesRappels depotDesRappels() {
        return rappels;
    }

    @Override
    public DepotHorairesTypes depotDesHorairesTypes() {
        return horaires;
    }
}
