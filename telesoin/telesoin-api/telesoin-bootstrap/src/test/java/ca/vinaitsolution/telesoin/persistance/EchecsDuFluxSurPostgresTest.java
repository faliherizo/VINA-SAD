package ca.vinaitsolution.telesoin.persistance;

import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Les échecs du flux analytique partagés, sur PostgreSQL réel (critère 11.3, Devis 17.5; ADR-0210) : même contrat
 * que ceux de l'instance, et que sur SQL Server ({@link EchecsDuFluxSurSqlServerTest}).
 */
@DisplayName("Échecs du flux analytique partagés, sur PostgreSQL")
class EchecsDuFluxSurPostgresTest extends SurPostgresReel implements ContratDesEchecsDuFluxPartages {

    @Autowired private JdbcTemplate jdbc;

    @Override
    public JdbcTemplate jdbc() {
        return jdbc;
    }
}
