package ca.vinaitsolution.telesoin.infrastructure.sgbd;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * SQL Server et Azure SQL : UUID en {@code uniqueidentifier}, que le pilote Microsoft rend en texte. La valeur passe
 * donc dans les deux sens par sa forme textuelle canonique, que SQL Server convertit sans perte (vérifié par
 * {@code ContratDuDialecteSql} sur SQL Server réel). {@code getObject(…, UUID.class)}, partout dans les adaptateurs
 * PostgreSQL, n'est pas un appel portable. Bornes en {@code offset … rows fetch next … rows only} (norme SQL:2008),
 * derrière un {@code order by} obligatoire. Upserts en {@code merge … with (updlock, holdlock)} (US-609-e).
 */
public final class DialecteSqlServer implements DialecteSql {

    private static final int ECHEC_DE_CONNEXION = 18456;

    @Override
    public Sgbd sgbd() {
        return Sgbd.SQL_SERVER;
    }

    @Override
    public Object versBase(UUID valeur) {
        return valeur == null ? null : valeur.toString();
    }

    @Override
    public int typeUuid() {
        return Types.VARCHAR;
    }

    @Override
    public UUID lireUuid(ResultSet ligne, String colonne) throws SQLException {
        String texte = ligne.getString(colonne);
        return texte == null ? null : UUID.fromString(texte);
    }

    /** {@code offset 0 rows} : SQL Server n'admet pas {@code fetch next} sans {@code offset}. */
    @Override
    public String limiter(String nombre) {
        return "offset 0 rows fetch next " + BorneDeRequete.exiger(nombre) + " rows only";
    }

    @Override
    public String paginer(String nombre, String decalage) {
        return "offset " + BorneDeRequete.exigerNommeeOuEntiere(decalage) + " rows fetch next "
                + BorneDeRequete.exigerNommeeOuEntiere(nombre) + " rows only";
    }

    /** {@code offset ? rows fetch next ? rows only} : le décalage se lie avant le nombre. */
    @Override
    public String paginerParPosition() {
        return "offset ? rows fetch next ? rows only";
    }

    @Override
    public List<Object> bornesDePage(Object nombre, Object decalage) {
        return List.of(decalage, nombre);
    }

    /**
     * Le catalogue de SQL Server : {@code INFORMATION_SCHEMA}, et la propriété étendue {@code MS_Description} de
     * l'objet et de chaque colonne, que posent les migrations SQL Server (et Liquibase pour les {@code remarks} des
     * fichiers portables). Noms des vues du catalogue en majuscules : ils restent justes dans une base au classement
     * sensible à la casse.
     */
    @Override
    public String tablesDuSchemaCourant() {
        return dictionnaire("BASE TABLE", "schema_name()");
    }

    @Override
    public String vuesDuSchema() {
        return dictionnaire("VIEW", "?");
    }

    private static String dictionnaire(String nature, String schema) {
        return """
                select c.TABLE_NAME as objet, c.COLUMN_NAME as colonne, c.DATA_TYPE as type, c.IS_NULLABLE as nullable,
                       coalesce(cast(po.value as nvarchar(4000)), N'') as description_objet,
                       coalesce(cast(pc.value as nvarchar(4000)), N'') as description_colonne
                from INFORMATION_SCHEMA.COLUMNS c
                join INFORMATION_SCHEMA.TABLES t
                  on t.TABLE_SCHEMA = c.TABLE_SCHEMA and t.TABLE_NAME = c.TABLE_NAME and t.TABLE_TYPE = '%s'
                join sys.objects o on o.name = c.TABLE_NAME and schema_name(o.schema_id) = c.TABLE_SCHEMA
                left join sys.extended_properties po
                  on po.class = 1 and po.major_id = o.object_id and po.minor_id = 0 and po.name = N'MS_Description'
                left join sys.columns col on col.object_id = o.object_id and col.name = c.COLUMN_NAME
                left join sys.extended_properties pc on pc.class = 1 and pc.major_id = o.object_id
                  and pc.minor_id = col.column_id and pc.name = N'MS_Description'
                where c.TABLE_SCHEMA = %s
                order by c.TABLE_NAME, c.ORDINAL_POSITION
                """.formatted(nature, schema);
    }

    /** Erreur 18456 : « Login failed » — compte inconnu, mot de passe faux, ou droit de connexion retiré. */
    @Override
    public boolean refusDAuthentification(SQLException echec) {
        return echec.getErrorCode() == ECHEC_DE_CONNEXION;
    }

    /**
     * {@code merge … with (holdlock)} : sans le verrou de plage, deux écritures simultanées de la même clé passeraient
     * toutes deux la branche « absente » et la seconde heurterait la clé unique — constaté sur SQL Server réel pour les
     * sessions (ADR-0224). Le {@code merge} lit la cible sous verrous de mise à jour, incompatibles entre eux : les
     * écritures concurrentes d'une clé se suivent au lieu de s'interbloquer. Un conflit sur plusieurs clés (le
     * {@code on conflict} sans cible de PostgreSQL) se compare clé par clé, en {@code or}. Avec ce {@code or}, SQL Server
     * lit plusieurs index et, sous {@code holdlock} seul, peut y poser des verrous de plage partagés : deux sessions
     * qui veulent ensuite insérer s'attendent alors l'une l'autre (interblocage 1205, constaté en CI sur
     * {@code surChaqueCleSousConcurrence}). {@code updlock} rend ces verrous de plage incompatibles entre eux : les
     * écritures concurrentes se suivent.
     */
    @Override
    public String upsert(Upsert upsert) {
        List<String> colonnes = upsert.colonnes();
        StringBuilder sql = new StringBuilder("merge ").append(upsert.table())
                .append(" with (updlock, holdlock) as cible using (select ")
                .append(IntStream.range(0, colonnes.size())
                        .mapToObj(rang -> upsert.valeurs().get(rang) + " as " + colonnes.get(rang))
                        .collect(Collectors.joining(", ")))
                .append(") as source on ").append(upsert.cles().stream()
                        .map(cle -> cle.stream().map(colonne -> "cible." + colonne + " = source." + colonne)
                                .collect(Collectors.joining(" and ", "(", ")")))
                        .collect(Collectors.joining(" or ")));
        if (!upsert.affectations().isEmpty()) {
            sql.append(" when matched then update set ").append(upsert.affectations().stream()
                    .map(affectation -> affectation.colonne() + " = " + (affectation.incrementee()
                            ? "cible." + affectation.colonne() + " + 1" : "source." + affectation.colonne()))
                    .collect(Collectors.joining(", ")));
        }
        sql.append(" when not matched then insert (").append(String.join(", ", colonnes)).append(") values (")
                .append(colonnes.stream().map(colonne -> "source." + colonne).collect(Collectors.joining(", ")))
                .append(')');
        upsert.renvoyee().ifPresent(colonne -> sql.append(" output inserted.").append(colonne));
        return sql.append(';').toString();
    }
}
