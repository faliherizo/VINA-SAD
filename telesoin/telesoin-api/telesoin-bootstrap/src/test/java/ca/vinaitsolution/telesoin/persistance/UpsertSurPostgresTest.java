package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.ContratDeLUpsert;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import javax.sql.DataSource;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * L'upsert du dialecte PostgreSQL tient le contrat commun sur PostgreSQL réel (US-609-e, ADR-0226), par la source de
 * données de l'application : les écritures passent sous son rôle, comme celles des adaptateurs.
 */
@DisplayName("Upsert du dialecte PostgreSQL, sur PostgreSQL")
class UpsertSurPostgresTest extends SurPostgresReel implements ContratDeLUpsert {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private DialecteSql dialecte;
    @Autowired private CloisonnementDeLaBase cloisonnement;
    @Autowired private DataSource source;

    @Override
    public DialecteSql dialecte() {
        return dialecte;
    }

    @Override
    public JdbcTemplate jdbc() {
        return jdbc;
    }

    /** Le rôle de l'application ne crée pas de table : le schéma d'essai se crée sous le motif des migrations. */
    @Override
    public void creerLesTablesDEssai(String ddl) {
        cloisonnement.contourner(MotifDeContournement.MIGRATION, () -> {
            new JdbcTemplate(source).execute(ddl + """
                    grant usage on schema essai_upsert to telesoin_application;
                    grant select, insert, update, delete on all tables in schema essai_upsert to telesoin_application;
                    """);
            return null;
        });
    }
}
