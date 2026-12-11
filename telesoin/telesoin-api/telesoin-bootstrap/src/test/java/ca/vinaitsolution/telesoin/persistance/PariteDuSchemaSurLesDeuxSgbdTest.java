package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * US-609-g (ADR-0228) — le journal SQL Server suit l'historique PostgreSQL, table pour table.
 *
 * <p>Le schéma métier de SQL Server (300 à 303) est rédigé depuis l'état final de l'historique PostgreSQL
 * ({@code GenerationDuJournalSqlServerTest}). Une migration PostgreSQL ajoutée sans son pendant SQL Server — table,
 * colonne, nullabilité, clé primaire ou clé étrangère — fait échouer cette garde : les deux bases restent le même
 * modèle, et l'application les sert sans condition sur le SGBD. Les types ne sont pas comparés un à un (la table de
 * conversion est celle de {@code TraductionVersSqlServer}, éprouvée par le démarrage de l'API, que valide Hibernate).
 */
@Tag(SurSqlServerReel.MARQUE)
@DisplayName("Parité du schéma métier entre PostgreSQL et SQL Server (US-609-g)")
class PariteDuSchemaSurLesDeuxSgbdTest extends SurPostgresReel {

    /** Une colonne : table, nom, obligatoire ou non. */
    private static final String COLONNES_SQL_SERVER = """
            select concat(lower(t.name), '.', lower(c.name), case when c.is_nullable = 1 then '' else ' not null' end)
              from sys.tables t join sys.columns c on c.object_id = t.object_id
             where schema_name(t.schema_id) = 'dbo' and t.is_ms_shipped = 0
               and t.name not in ('DATABASECHANGELOG', 'DATABASECHANGELOGLOCK')""";

    /** Une clé primaire : table, colonnes dans l'ordre de la clé. */
    private static final String CLES_PRIMAIRES_SQL_SERVER = """
            select concat(lower(t.name), ' (', string_agg(lower(c.name), ', ') within group (order by ic.key_ordinal), ')')
              from sys.tables t
              join sys.indexes i on i.object_id = t.object_id and i.is_primary_key = 1
              join sys.index_columns ic on ic.object_id = i.object_id and ic.index_id = i.index_id
              join sys.columns c on c.object_id = ic.object_id and c.column_id = ic.column_id
             where schema_name(t.schema_id) = 'dbo'
               and t.name not in ('DATABASECHANGELOG', 'DATABASECHANGELOGLOCK')
             group by t.name""";

    /** Une clé étrangère : table, colonnes, table visée et colonnes visées. */
    private static final String CLES_ETRANGERES_SQL_SERVER = """
            select concat(lower(object_name(f.parent_object_id)), ' (',
                          string_agg(lower(col_name(k.parent_object_id, k.parent_column_id)), ', ')
                              within group (order by k.constraint_column_id),
                          ') -> ', lower(object_name(f.referenced_object_id)), ' (',
                          string_agg(lower(col_name(k.referenced_object_id, k.referenced_column_id)), ', ')
                              within group (order by k.constraint_column_id), ')')
              from sys.foreign_keys f join sys.foreign_key_columns k on k.constraint_object_id = f.object_id
             where schema_name(f.schema_id) = 'dbo'
             group by f.object_id, f.parent_object_id, f.referenced_object_id""";

    private static SchemaPostgres postgres() {
        DriverManagerDataSource proprietaire = new DriverManagerDataSource(conteneur().getJdbcUrl(),
                conteneur().getUsername(), conteneur().getPassword());
        return SchemaPostgres.lire(new JdbcTemplate(proprietaire));
    }

    private static Set<String> sqlServer(String requete) {
        return new TreeSet<>(new JdbcTemplate(SurSqlServerReel.source()).queryForList(requete, String.class));
    }

    @Test
    @DisplayName("chaque table et chaque colonne de PostgreSQL existent sur SQL Server, avec la même nullabilité")
    void tablesEtColonnes() {
        Set<String> colonnesPostgres = new TreeSet<>();
        postgres().tables().values().forEach(table -> table.colonnes().forEach(colonne -> colonnesPostgres.add(
                table.nom() + "." + colonne.nom() + (colonne.obligatoire() ? " not null" : ""))));

        assertThat(colonnesPostgres).hasSizeGreaterThan(2500);
        assertThat(sqlServer(COLONNES_SQL_SERVER)).as("colonnes SQL Server, comparées à PostgreSQL")
                .containsAll(colonnesPostgres);
    }

    @Test
    @DisplayName("chaque clé primaire et chaque clé étrangère de PostgreSQL ont leur pendant sur SQL Server")
    void clesPrimairesEtEtrangeres() {
        Set<String> primaires = new TreeSet<>();
        Set<String> etrangeres = new TreeSet<>();
        postgres().tables().values().forEach(table -> table.contraintes().forEach(contrainte -> {
            String colonnes = " (" + String.join(", ", contrainte.colonnes()).toLowerCase(Locale.ROOT) + ")";
            if (contrainte.nature() == 'p') {
                primaires.add(table.nom() + colonnes);
            } else if (contrainte.nature() == 'f') {
                etrangeres.add(table.nom() + colonnes + " -> " + contrainte.tableReferencee() + " ("
                        + String.join(", ", contrainte.colonnesReferencees()).toLowerCase(Locale.ROOT) + ")");
            }
        }));

        assertThat(primaires).hasSizeGreaterThan(300);
        assertThat(sqlServer(CLES_PRIMAIRES_SQL_SERVER)).as("clés primaires").containsAll(primaires);
        assertThat(sqlServer(CLES_ETRANGERES_SQL_SERVER)).as("clés étrangères").containsAll(etrangeres);
    }
}
