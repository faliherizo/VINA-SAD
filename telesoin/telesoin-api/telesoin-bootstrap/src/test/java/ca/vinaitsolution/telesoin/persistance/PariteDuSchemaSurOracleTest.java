package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * US-609-i-1 (ADR-0260) — le journal d'Oracle suit l'historique PostgreSQL, table pour table, comme celui de
 * SQL Server ({@link PariteDuSchemaSurLesDeuxSgbdTest}).
 *
 * <p>Le schéma métier d'Oracle (400 à 403) est rédigé depuis l'état final de l'historique PostgreSQL
 * ({@code GenerationDuJournalOracleTest}). Une migration PostgreSQL sans son pendant Oracle — table, colonne,
 * nullabilité, clé primaire ou clé étrangère — fait échouer cette garde. Les types ne sont pas comparés un à un : la
 * table de conversion est celle de {@code TraductionVersOracle}, que valide Hibernate au démarrage de l'API
 * ({@link DemarrageSurOracleTest}).
 */
@Tag(SurOracleReel.MARQUE)
@ExtendWith(OracleSurDemande.class)
@DisplayName("Parité du schéma métier entre PostgreSQL et Oracle (US-609-i-1)")
class PariteDuSchemaSurOracleTest extends SurPostgresReel {

    /** Une colonne : table, nom, obligatoire ou non. */
    private static final String COLONNES_ORACLE = """
            select lower(c.table_name) || '.' || lower(c.column_name)
                   || case when c.nullable = 'Y' then '' else ' not null' end
              from user_tab_columns c join user_tables t on t.table_name = c.table_name
             where c.table_name not like 'DATABASECHANGELOG%'""";

    /** Une clé primaire : table, colonnes dans l'ordre de la clé. */
    private static final String CLES_PRIMAIRES_ORACLE = """
            select lower(c.table_name) || ' ('
                   || listagg(lower(k.column_name), ', ') within group (order by k.position) || ')'
              from user_constraints c join user_cons_columns k on k.constraint_name = c.constraint_name
             where c.constraint_type = 'P' and c.table_name not like 'DATABASECHANGELOG%'
             group by c.table_name""";

    /** Une clé étrangère : table, colonnes, table visée et colonnes visées. */
    private static final String CLES_ETRANGERES_ORACLE = """
            select lower(c.table_name) || ' ('
                   || listagg(lower(k.column_name), ', ') within group (order by k.position) || ') -> '
                   || lower(r.table_name) || ' ('
                   || (select listagg(lower(v.column_name), ', ') within group (order by v.position)
                         from user_cons_columns v where v.constraint_name = c.r_constraint_name) || ')'
              from user_constraints c
              join user_cons_columns k on k.constraint_name = c.constraint_name
              join user_constraints r on r.constraint_name = c.r_constraint_name
             where c.constraint_type = 'R'
             group by c.constraint_name, c.table_name, r.table_name, c.r_constraint_name""";

    private static SchemaPostgres postgres() {
        DriverManagerDataSource proprietaire = new DriverManagerDataSource(conteneur().getJdbcUrl(),
                conteneur().getUsername(), conteneur().getPassword());
        return SchemaPostgres.lire(new JdbcTemplate(proprietaire));
    }

    private static Set<String> oracle(String requete) {
        return new TreeSet<>(new JdbcTemplate(SurOracleReel.source()).queryForList(requete, String.class));
    }

    @Test
    @DisplayName("chaque table et chaque colonne de PostgreSQL existent sur Oracle, avec la même nullabilité")
    void tablesEtColonnes() {
        Set<String> colonnesPostgres = new TreeSet<>();
        postgres().tables().values().forEach(table -> table.colonnes().forEach(colonne -> colonnesPostgres.add(
                table.nom() + "." + colonne.nom() + (colonne.obligatoire() ? " not null" : ""))));

        assertThat(colonnesPostgres).hasSizeGreaterThan(2500);
        assertThat(oracle(COLONNES_ORACLE)).as("colonnes Oracle, comparées à PostgreSQL").containsAll(colonnesPostgres);
    }

    @Test
    @DisplayName("chaque clé primaire et chaque clé étrangère de PostgreSQL ont leur pendant sur Oracle")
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
        assertThat(oracle(CLES_PRIMAIRES_ORACLE)).as("clés primaires").containsAll(primaires);
        assertThat(oracle(CLES_ETRANGERES_ORACLE)).as("clés étrangères").containsAll(etrangeres);
    }
}
