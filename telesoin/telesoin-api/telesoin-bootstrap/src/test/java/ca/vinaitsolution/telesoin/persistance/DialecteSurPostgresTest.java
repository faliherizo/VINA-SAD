package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.infrastructure.sgbd.ContratDuDialecteSql;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.Sgbd;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Le dialecte que l'application configure par défaut tient le contrat commun sur PostgreSQL réel (US-609,
 * ADR-0213), et le journal PostgreSQL filtre le fichier portable 251 sans toucher à la table de la 093.
 */
@DisplayName("Dialecte PostgreSQL, sur PostgreSQL")
class DialecteSurPostgresTest extends SurPostgresReel implements ContratDuDialecteSql {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private DialecteSql dialecte;

    @Override
    public DialecteSql dialecte() {
        return dialecte;
    }

    @Override
    public JdbcTemplate jdbc() {
        return jdbc;
    }

    @Test
    @DisplayName("sans réglage, l'application sert PostgreSQL")
    void postgresParDefaut() {
        assertThat(dialecte.sgbd()).isEqualTo(Sgbd.POSTGRESQL);
    }

    @Test
    @DisplayName("le changement portable 251 n'est pas joué sur PostgreSQL : la table reste celle de la 093")
    void portableFiltreSurPostgres() {
        assertThat(jdbc.queryForObject(
                "select count(*) from databasechangelog where id = '251-compteur-de-debit-portable'", Long.class))
                .isZero();
        assertThat(jdbc.queryForObject("""
                select data_type from information_schema.columns
                 where table_name = 'compteur_de_debit' and column_name = 'debut_fenetre'
                """, String.class)).isEqualTo("timestamp with time zone");
    }
}
