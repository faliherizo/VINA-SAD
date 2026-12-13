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
 * derrière un {@code order by} obligatoire. Upserts en {@code merge … with (updlock, holdlock)} (US-609-e), clés
 * converties au type de leur colonne (ADR-0246); conflit sur plusieurs clés en {@code insert … where not exists}, une
 * recherche ponctuelle par clé (avenant à ADR-0246).
 */
public final class DialecteSqlServer implements DialecteSql {

    private static final int ECHEC_DE_CONNEXION = 18456;

    /*
     * SQLServerConnection.TRANSACTION_SNAPSHOT du pilote Microsoft (0x1000), recopiée plutôt qu'importée : ce dialecte
     * ne dépend pas du pilote, que seul le profil sqlserver embarque.
     */
    static final int TRANSACTION_SNAPSHOT = 0x1000;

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

    /**
     * L'isolation par instantané ({@code SNAPSHOT}), permise sur la base par la migration 389 : la photographie lit
     * les versions des lignes au début de la transaction, sans verrou partagé. La lecture répétable de SQL Server, elle,
     * garde un verrou partagé sur chaque ligne lue jusqu'à la fin, et l'escalade en verrou de table au-delà de quelques
     * milliers : l'export d'un établissement y bloquerait les écritures de tous les établissements de la base.
     */
    @Override
    public int isolationDeLaPhotographie() {
        return TRANSACTION_SNAPSHOT;
    }

    /** Erreur 18456 : « Login failed » — compte inconnu, mot de passe faux, ou droit de connexion retiré. */
    @Override
    public boolean refusDAuthentification(SQLException echec) {
        return echec.getErrorCode() == ECHEC_DE_CONNEXION;
    }

    /**
     * {@code merge … with (updlock, holdlock)} : sans le verrou de plage, deux écritures simultanées de la même clé
     * passeraient toutes deux la branche « absente » et la seconde heurterait la clé unique — constaté sur SQL Server
     * réel pour les sessions (ADR-0224). Sous {@code updlock}, les verrous de plage posés par la lecture de la cible
     * sont incompatibles entre eux : les écritures concurrentes d'une clé se suivent.
     *
     * <p>Encore faut-il que cette lecture ne pose qu'<em>un</em> verrou : celui de la clé cherchée, par une recherche
     * ponctuelle dans l'index unique. Le pilote Microsoft envoie chaque chaîne en {@code nvarchar}; comparée à une
     * colonne {@code varchar}, c'est la colonne que SQL Server convertit (préséance des types), et la recherche devient
     * un parcours de l'index — un verrou de plage sur chaque clé lue, pris dans l'ordre de l'index pendant que d'autres
     * écritures y insèrent. Deux écritures de la même clé neuve s'y croisent alors sur deux clés voisines : interblocage
     * 1205, constaté en CI sur {@code ignorerSousConcurrence} et reproduit en poste (757 interblocages sur 1000 tours
     * sous le classement de la base, {@code French_100_CS_AS_SC_UTF8}; graphe : deux {@code RangeS-U} croisés sur
     * {@code uq_essai_upsert_cle}, ADR-0246). Le dialecte ignore le type des colonnes; il le fait donc dire par la
     * table : {@code isnull(gabarit.colonne, valeur)} prend le type de la colonne, d'une jointure {@code on 1 = 0} que
     * l'optimiseur retire sans la lire. La valeur est convertie, pas la colonne : la recherche redevient ponctuelle
     * (0 interblocage sur 1000 tours par variante, validation automatique comme transaction englobante). {@code isnull} tronquerait
     * sans bruit une valeur trop longue pour la colonne : la clé typée doit donc encore égaler la valeur reçue, faute
     * de quoi la ligne passe à l'insertion, qui refuse la troncature comme avant. Chaque paramètre reste écrit une
     * seule fois.
     *
     * <p>Un conflit sur plusieurs clés (le {@code on conflict} sans cible de PostgreSQL) ne passe pas par {@code merge} :
     * son {@code on (clé 1) or (clé 2)} n'est pas une recherche ponctuelle. Sur une table de quelques centaines de
     * lignes, l'optimiseur le rend par un parcours ordonné de l'index unique suivi d'un filtre ({@code Index Scan} +
     * {@code Filter}) : sous {@code holdlock}, un verrou de plage sur chaque clé lue, et les écritures simultanées d'une
     * clé neuve s'y croisent (interblocage 1205 en CI sur {@code surChaqueCleSousConcurrence}; graphe : trois
     * {@code RangeS-U} croisés sur deux clés de {@code uq_essai_upsert_cle}; 29 interblocages sur 300 tours en poste,
     * table neuve). Plus grosse, la même table reçoit une union de deux recherches : le plan, donc le défaut, dépend du
     * volume. L'écriture devient {@code insert … select … where not exists (…) and not exists (…)}, un
     * {@code not exists} par clé sous {@code updlock, holdlock} : chacun est une recherche ponctuelle dans son propre
     * index unique ({@code Left Anti Semi Join} sur deux {@code Seek}), qui ne verrouille que la clé cherchée (avenant à
     * ADR-0246 : 0 interblocage sur 1000 tours). Seule l'ignorance est permise sur plusieurs clés ({@link Upsert}) : il
     * n'y a ni branche « présente » ni remplacement à rédiger.
     */
    @Override
    public String upsert(Upsert upsert) {
        if (upsert.cles().size() > 1) {
            return insererSiAucuneCle(upsert);
        }
        StringBuilder sql = new StringBuilder("merge ").append(upsert.table())
                .append(" with (updlock, holdlock) as cible using ").append(source(upsert)).append(" on ")
                .append(upsert.cles().stream().map(DialecteSqlServer::comparaison).collect(Collectors.joining(" or ")));
        if (!upsert.affectations().isEmpty()) {
            sql.append(" when matched then update set ").append(upsert.affectations().stream()
                    .map(affectation -> affectation.colonne() + " = " + (affectation.incrementee()
                            ? "cible." + affectation.colonne() + " + 1" : "source." + affectation.colonne()))
                    .collect(Collectors.joining(", ")));
        }
        List<String> colonnes = upsert.colonnes();
        sql.append(" when not matched then insert (").append(String.join(", ", colonnes)).append(") values (")
                .append(colonnes.stream().map(colonne -> "source." + colonne).collect(Collectors.joining(", ")))
                .append(')');
        upsert.renvoyee().ifPresent(colonne -> sql.append(" output inserted.").append(colonne));
        return sql.append(';').toString();
    }

    /**
     * L'insertion, si aucune des clés ne trouve de ligne : un {@code not exists} par clé, chacun une recherche
     * ponctuelle verrouillée jusqu'à la fin de la transaction, dans l'ordre où les clés sont nommées.
     */
    private static String insererSiAucuneCle(Upsert upsert) {
        List<String> colonnes = upsert.colonnes();
        StringBuilder sql = new StringBuilder("insert into ").append(upsert.table()).append(" (")
                .append(String.join(", ", colonnes)).append(')');
        upsert.renvoyee().ifPresent(colonne -> sql.append(" output inserted.").append(colonne));
        return sql.append(" select ").append(colonnes.stream().map(colonne -> "source." + colonne)
                        .collect(Collectors.joining(", "))).append(" from ").append(source(upsert)).append(" where ")
                .append(upsert.cles().stream().map(cle -> "not exists (select 1 from " + upsert.table()
                        + " as cible with (updlock, holdlock) where " + comparaison(cle) + ")")
                        .collect(Collectors.joining(" and ")))
                .append(';').toString();
    }

    /**
     * Les valeurs reçues telles quelles (pour l'insertion et le remplacement), plus chaque colonne de clé convertie au
     * type de la table, sous un nom qu'aucune colonne validée ne peut porter ({@code [typee.colonne]}).
     */
    private static String source(Upsert upsert) {
        List<String> colonnes = upsert.colonnes();
        String recues = IntStream.range(0, colonnes.size())
                .mapToObj(rang -> upsert.valeurs().get(rang) + " as " + colonnes.get(rang))
                .collect(Collectors.joining(", "));
        String typees = upsert.cles().stream().flatMap(List::stream).distinct()
                .map(colonne -> "isnull(gabarit." + colonne + ", recue." + colonne + ") as " + typee(colonne))
                .collect(Collectors.joining(", "));
        return "(select " + colonnes.stream().map(colonne -> "recue." + colonne).collect(Collectors.joining(", "))
                + ", " + typees + " from (select " + recues + ") as recue left join " + upsert.table()
                + " as gabarit on 1 = 0) as source";
    }

    private static String comparaison(List<String> cle) {
        return cle.stream().map(colonne -> "cible." + colonne + " = source." + typee(colonne) + " and source."
                + typee(colonne) + " = source." + colonne).collect(Collectors.joining(" and ", "(", ")"));
    }

    private static String typee(String colonne) {
        return "[typee." + colonne + "]";
    }
}
