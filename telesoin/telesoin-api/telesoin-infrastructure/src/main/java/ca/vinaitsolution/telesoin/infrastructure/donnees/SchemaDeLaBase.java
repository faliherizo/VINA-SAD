package ca.vinaitsolution.telesoin.infrastructure.donnees;

import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Lit le schéma dans le catalogue de la base : tables, colonnes, types et commentaires.
 *
 * <p>Le périmètre de l'export et son dictionnaire partent de ce que la base contient réellement, non
 * d'une liste tenue à la main : une table ajoutée par une migration apparaît d'elle-même — et, si
 * personne ne l'a classée ni décrite, l'export le refuse et le test sur PostgreSQL échoue.
 *
 * <p>Le catalogue se lit par le dialecte du SGBD servi (US-609-f, ADR-0227) : {@code information_schema} et
 * {@code pg_class} sur PostgreSQL, {@code INFORMATION_SCHEMA} et {@code MS_Description} sur SQL Server. Les types
 * sont rendus dans la langue du SGBD.
 *
 * <p>Classe de la couche SQL par SGBD (ADR-0229, ADR-0258), en JDBC à dessein : le métamodèle JPA ne connaît que les
 * tables mappées. Lire le périmètre de l'export par lui laisserait hors du paquet, sans le dire, toute table qu'aucune
 * entité ne décrit — tables des bibliothèques, tables écrites par la seule couche de sécurité, table ajoutée par une
 * migration avant son entité.
 */
@Component
public class SchemaDeLaBase {

    /* Noms en majuscules : le journal de Liquibase les crée ainsi sur SQL Server, et PostgreSQL les replie. */
    private static final String DERNIERE_MIGRATION = "select ID from DATABASECHANGELOG order by ORDEREXECUTED desc ";

    private final JdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public SchemaDeLaBase(JdbcTemplate jdbc, DialecteSql dialecte) {
        this.jdbc = jdbc;
        this.dialecte = dialecte;
    }

    /** Tables du schéma courant, par ordre alphabétique. */
    public List<TableDuSchema> tables() {
        Map<String, String> descriptions = new LinkedHashMap<>();
        Map<String, List<TableDuSchema.ColonneDuSchema>> colonnes = new LinkedHashMap<>();
        jdbc.query(dialecte.tablesDuSchemaCourant(), ligne -> {
            String table = ligne.getString("objet");
            descriptions.putIfAbsent(table, ligne.getString("description_objet"));
            colonnes.computeIfAbsent(table, cle -> new ArrayList<>()).add(new TableDuSchema.ColonneDuSchema(
                    ligne.getString("colonne"), ligne.getString("type"),
                    "NO".equals(ligne.getString("nullable")), ligne.getString("description_colonne")));
        });
        return colonnes.entrySet().stream()
                .map(table -> new TableDuSchema(table.getKey(), descriptions.get(table.getKey()), table.getValue()))
                .toList();
    }

    /** Dernière migration appliquée : la version du schéma dont le paquet est extrait. */
    public String versionDuSchema() {
        return jdbc.queryForObject(DERNIERE_MIGRATION + dialecte.limiter("1"), String.class);
    }
}
