package ca.vinaitsolution.telesoin.infrastructure.donnees;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Lit le schéma dans le catalogue de PostgreSQL : tables, colonnes, types et commentaires.
 *
 * <p>Le périmètre de l'export et son dictionnaire partent de ce que la base contient réellement, non
 * d'une liste tenue à la main : une table ajoutée par une migration apparaît d'elle-même — et, si
 * personne ne l'a classée ni décrite, l'export le refuse et le test sur PostgreSQL échoue.
 */
@Component
public class SchemaDeLaBase {

    private static final String COLONNES = """
            select c.table_name, c.column_name, c.data_type, c.is_nullable,
                   coalesce(obj_description(cls.oid, 'pg_class'), '') as description_table,
                   coalesce(col_description(cls.oid, c.ordinal_position), '') as description_colonne
            from information_schema.columns c
            join information_schema.tables t
              on t.table_schema = c.table_schema and t.table_name = c.table_name and t.table_type = 'BASE TABLE'
            join pg_catalog.pg_namespace ns on ns.nspname = c.table_schema
            join pg_catalog.pg_class cls on cls.relnamespace = ns.oid and cls.relname = c.table_name
            where c.table_schema = current_schema()
            order by c.table_name, c.ordinal_position
            """;

    private final JdbcTemplate jdbc;

    public SchemaDeLaBase(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Tables du schéma courant, par ordre alphabétique. */
    public List<TableDuSchema> tables() {
        Map<String, String> descriptions = new LinkedHashMap<>();
        Map<String, List<TableDuSchema.ColonneDuSchema>> colonnes = new LinkedHashMap<>();
        jdbc.query(COLONNES, ligne -> {
            String table = ligne.getString("table_name");
            descriptions.putIfAbsent(table, ligne.getString("description_table"));
            colonnes.computeIfAbsent(table, cle -> new ArrayList<>()).add(new TableDuSchema.ColonneDuSchema(
                    ligne.getString("column_name"), ligne.getString("data_type"),
                    "NO".equals(ligne.getString("is_nullable")), ligne.getString("description_colonne")));
        });
        return colonnes.entrySet().stream()
                .map(table -> new TableDuSchema(table.getKey(), descriptions.get(table.getKey()), table.getValue()))
                .toList();
    }

    /** Dernière migration appliquée : la version du schéma dont le paquet est extrait. */
    public String versionDuSchema() {
        return jdbc.queryForObject(
                "select id from databasechangelog order by orderexecuted desc limit 1", String.class);
    }
}
