package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Les sessions HTTP partagées, sur PostgreSQL réel (Devis 17.5; ADR-0049, ADR-0224) : le même contrat que sur
 * SQL Server ({@link SessionsPartageesSurSqlServerTest}), sur la table de la 093 que PostgreSQL trouve sous le nom en
 * capitales de la configuration.
 */
@DisplayName("Sessions HTTP partagées, sur PostgreSQL")
class SessionsPartageesSurPostgresTest extends SurPostgresReel implements ContratDesSessionsPartagees {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private DialecteSql dialecte;

    @Override
    public JdbcTemplate jdbc() {
        return jdbc;
    }

    @Override
    public DialecteSql dialecte() {
        return dialecte;
    }
}
