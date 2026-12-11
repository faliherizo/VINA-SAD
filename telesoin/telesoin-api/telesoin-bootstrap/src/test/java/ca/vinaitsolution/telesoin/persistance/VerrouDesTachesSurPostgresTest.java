package ca.vinaitsolution.telesoin.persistance;

import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Le verrou des tâches planifiées, sur PostgreSQL réel (Devis 17.5; ADR-0049, ADR-0224) : le même contrat que sur
 * SQL Server ({@link VerrouDesTachesSurSqlServerTest}).
 */
@DisplayName("Verrou des tâches planifiées, sur PostgreSQL")
class VerrouDesTachesSurPostgresTest extends SurPostgresReel implements ContratDuVerrouDesTaches {

    @Autowired private JdbcTemplate jdbc;

    @Override
    public JdbcTemplate jdbc() {
        return jdbc;
    }
}
