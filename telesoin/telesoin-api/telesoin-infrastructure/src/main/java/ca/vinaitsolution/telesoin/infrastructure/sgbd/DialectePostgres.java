package ca.vinaitsolution.telesoin.infrastructure.sgbd;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * PostgreSQL : type {@code uuid} natif, que le pilote lie et lit tel quel; bornes en {@code limit … offset …}, le
 * texte que les adaptateurs écrivaient avant le portage (US-609-d), à l'octet près. Upserts en {@code insert … on
 * conflict} (US-609-e) : l'index unique départage la ligne insérée et sa concurrente, sans verrou à poser.
 */
public final class DialectePostgres implements DialecteSql {

    @Override
    public Sgbd sgbd() {
        return Sgbd.POSTGRESQL;
    }

    @Override
    public Object versBase(UUID valeur) {
        return valeur;
    }

    @Override
    public int typeUuid() {
        return Types.OTHER;
    }

    @Override
    public UUID lireUuid(ResultSet ligne, String colonne) throws SQLException {
        return ligne.getObject(colonne, UUID.class);
    }

    @Override
    public String limiter(String nombre) {
        return "limit " + BorneDeRequete.exiger(nombre);
    }

    @Override
    public String paginer(String nombre, String decalage) {
        return "limit " + BorneDeRequete.exigerNommeeOuEntiere(nombre) + " offset "
                + BorneDeRequete.exigerNommeeOuEntiere(decalage);
    }

    /** {@code limit ? offset ?} : le texte du constructeur de requêtes analytiques avant le portage, à l'octet près. */
    @Override
    public String paginerParPosition() {
        return "limit ? offset ?";
    }

    @Override
    public List<Object> bornesDePage(Object nombre, Object decalage) {
        return List.of(nombre, decalage);
    }

    /** Le catalogue de PostgreSQL : {@code information_schema}, et les commentaires de {@code pg_class}. */
    @Override
    public String tablesDuSchemaCourant() {
        return dictionnaire("'r', 'p'", "current_schema()");
    }

    @Override
    public String vuesDuSchema() {
        return dictionnaire("'v'", "?");
    }

    /**
     * La nature (table, table partitionnée, vue) se lit dans {@code pg_class.relkind}, et non par une jointure à
     * {@code information_schema.tables} : joindre ces deux vues faisait relire tout le catalogue une fois par table
     * (353 relectures, jusqu'à 14 s), et l'écran « Dictionnaire de données » restait vide d'autant.
     */
    private static String dictionnaire(String nature, String schema) {
        return """
                select c.table_name as objet, c.column_name as colonne, c.data_type as type, c.is_nullable as nullable,
                       coalesce(obj_description(cls.oid, 'pg_class'), '') as description_objet,
                       coalesce(col_description(cls.oid, c.ordinal_position::int), '') as description_colonne
                from information_schema.columns c
                join pg_catalog.pg_namespace ns on ns.nspname = c.table_schema
                join pg_catalog.pg_class cls on cls.relnamespace = ns.oid and cls.relname = c.table_name
                  and cls.relkind in (%s)
                where c.table_schema = %s
                order by c.table_name, c.ordinal_position
                """.formatted(nature, schema);
    }

    /** Classe d'état SQL {@code 28} : autorisation refusée ({@code 28000}, {@code 28P01} pour un mot de passe faux). */
    /** La lecture répétable de PostgreSQL est un instantané multiversion : aucune lecture n'y pose de verrou. */
    @Override
    public int isolationDeLaPhotographie() {
        return Connection.TRANSACTION_REPEATABLE_READ;
    }

    @Override
    public boolean refusDAuthentification(SQLException echec) {
        return echec.getSQLState() != null && echec.getSQLState().startsWith("28");
    }

    /**
     * {@code insert into … on conflict …}, la cible du conflit telle que l'adaptateur la nommait avant le portage :
     * colonnes, contrainte, ou aucune (n'importe quelle clé unique). Sans alias : H2, base du profil par défaut, refuse
     * {@code insert into … as …}; la ligne présente se désigne dans un incrément par le nom de la table, la valeur
     * proposée se lit dans {@code excluded}.
     */
    @Override
    public String upsert(Upsert upsert) {
        StringBuilder sql = new StringBuilder("insert into ").append(upsert.table()).append(" (")
                .append(String.join(", ", upsert.colonnes())).append(") values (")
                .append(String.join(", ", upsert.valeurs())).append(") on conflict").append(cible(upsert));
        if (upsert.affectations().isEmpty()) {
            sql.append(" do nothing");
        } else {
            sql.append(" do update set ").append(upsert.affectations().stream()
                    .map(affectation -> affectation.colonne() + " = " + (affectation.incrementee()
                            ? nomCourt(upsert.table()) + "." + affectation.colonne() + " + 1"
                            : "excluded." + affectation.colonne()))
                    .collect(Collectors.joining(", ")));
        }
        upsert.renvoyee().ifPresent(colonne -> sql.append(" returning ").append(colonne));
        return sql.toString();
    }

    private static String nomCourt(String table) {
        return table.substring(table.lastIndexOf('.') + 1);
    }

    private static String cible(Upsert upsert) {
        return switch (upsert.cible()) {
            case COLONNES -> " (" + String.join(", ", upsert.cles().getFirst()) + ")";
            case CONTRAINTE -> " on constraint " + upsert.contrainte();
            case AUCUNE -> "";
        };
    }
}
