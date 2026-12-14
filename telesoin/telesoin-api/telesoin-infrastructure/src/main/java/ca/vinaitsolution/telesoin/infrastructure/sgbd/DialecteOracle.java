package ca.vinaitsolution.telesoin.infrastructure.sgbd;

import java.nio.ByteBuffer;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Oracle Database 23ai (US-609-i, ADR-0260) : UUID en {@code raw(16)}, seize octets dans l'ordre de leur forme
 * textuelle — le type qu'Hibernate attend d'un {@code UUID} sur Oracle, et celui de {@code vhp-persistance}
 * ({@code ca.vinaitsolution.vhp.persistance.oracle.DialecteOracle}). Bornes en {@code offset … rows fetch next … rows
 * only} (norme SQL:2008, Oracle 12c et plus), comme SQL Server.
 *
 * <p>Deux traits d'Oracle que ce dialecte ne cache pas, et que l'ADR-0260 règle :
 * <ul>
 *   <li>la chaîne vide est {@code null} : le dictionnaire rend une description absente nulle, et non vide;</li>
 *   <li>{@code merge} ne pose aucun verrou sur une clé absente : deux écritures simultanées d'une même clé neuve
 *   passent toutes deux la branche « absente », et la seconde, une fois la première validée, heurte l'index unique
 *   (ORA-00001). L'écriture reste atomique et la clé unique fait foi, mais l'appelant reçoit alors une violation
 *   d'unicité à reprendre une fois — la reprise est l'affaire de la couche SQL par SGBD (sous-lot i-4).</li>
 * </ul>
 */
public final class DialecteOracle implements DialecteSql {

    private static final int OCTETS_D_UN_UUID = 16;

    /**
     * ORA-01017 (compte ou mot de passe invalide), ORA-28000 (compte verrouillé), ORA-01045 (droit de session
     * retiré) : la même famille que l'erreur 18456 de SQL Server ou la classe {@code 28} de PostgreSQL.
     */
    private static final Set<Integer> REFUS_DES_IDENTIFIANTS = Set.of(1017, 28000, 1045);

    @Override
    public Sgbd sgbd() {
        return Sgbd.ORACLE;
    }

    @Override
    public Object versBase(UUID valeur) {
        if (valeur == null) {
            return null;
        }
        return ByteBuffer.allocate(OCTETS_D_UN_UUID).putLong(valeur.getMostSignificantBits())
                .putLong(valeur.getLeastSignificantBits()).array();
    }

    /** {@code Types.VARBINARY} : le type JDBC d'une colonne {@code raw}, que le pilote accepte nul. */
    @Override
    public int typeUuid() {
        return Types.VARBINARY;
    }

    @Override
    public UUID lireUuid(ResultSet ligne, String colonne) throws SQLException {
        byte[] octets = ligne.getBytes(colonne);
        if (octets == null) {
            return null;
        }
        if (octets.length != OCTETS_D_UN_UUID) {
            throw new SQLException("La colonne « " + colonne + " » porte " + octets.length
                    + " octets, et non les 16 d'un UUID.");
        }
        ByteBuffer tampon = ByteBuffer.wrap(octets);
        return new UUID(tampon.getLong(), tampon.getLong());
    }

    @Override
    public String limiter(String nombre) {
        return "fetch first " + BorneDeRequete.exiger(nombre) + " rows only";
    }

    @Override
    public String paginer(String nombre, String decalage) {
        return "offset " + BorneDeRequete.exigerNommeeOuEntiere(decalage) + " rows fetch next "
                + BorneDeRequete.exigerNommeeOuEntiere(nombre) + " rows only";
    }

    /** {@code offset ? rows fetch next ? rows only} : le décalage se lie avant le nombre, comme sur SQL Server. */
    @Override
    public String paginerParPosition() {
        return "offset ? rows fetch next ? rows only";
    }

    @Override
    public List<Object> bornesDePage(Object nombre, Object decalage) {
        return List.of(decalage, nombre);
    }

    /**
     * Le dictionnaire d'Oracle : {@code user_tab_columns} et les commentaires de {@code user_tab_comments} et
     * {@code user_col_comments}, noms rendus en minuscules comme sur les deux autres SGBD (Oracle range en majuscules
     * tout identifiant non cité). Une description absente se lit nulle : Oracle n'a pas de chaîne vide.
     */
    @Override
    public String tablesDuSchemaCourant() {
        return """
                select lower(c.table_name) as objet, lower(c.column_name) as colonne, lower(c.data_type) as type,
                       case c.nullable when 'Y' then 'YES' else 'NO' end as nullable,
                       tc.comments as description_objet, cc.comments as description_colonne
                from user_tab_columns c
                join user_tables t on t.table_name = c.table_name
                left join user_tab_comments tc on tc.table_name = c.table_name
                left join user_col_comments cc on cc.table_name = c.table_name and cc.column_name = c.column_name
                order by c.table_name, c.column_id
                """;
    }

    /** Les vues d'un schéma (un propriétaire, sur Oracle), nommé sans égard à la casse; un paramètre. */
    @Override
    public String vuesDuSchema() {
        return """
                select lower(c.table_name) as objet, lower(c.column_name) as colonne, lower(c.data_type) as type,
                       case c.nullable when 'Y' then 'YES' else 'NO' end as nullable,
                       tc.comments as description_objet, cc.comments as description_colonne
                from all_tab_columns c
                join all_views v on v.owner = c.owner and v.view_name = c.table_name
                left join all_tab_comments tc on tc.owner = c.owner and tc.table_name = c.table_name
                left join all_col_comments cc on cc.owner = c.owner and cc.table_name = c.table_name
                  and cc.column_name = c.column_name
                where c.owner = upper(?)
                order by c.table_name, c.column_id
                """;
    }

    @Override
    public boolean refusDAuthentification(SQLException echec) {
        return REFUS_DES_IDENTIFIANTS.contains(echec.getErrorCode());
    }

    /**
     * {@code serializable} : sur Oracle, une lecture cohérente au niveau de la transaction — chaque lecture voit la
     * base de son premier instant, par les versions d'annulation, sans aucun verrou de lecture. Oracle n'offre pas
     * de lecture répétable; et les écritures des autres n'attendent jamais une lecture.
     */
    @Override
    public int isolationDeLaPhotographie() {
        return Connection.TRANSACTION_SERIALIZABLE;
    }

    /**
     * {@code merge into … using (select … from dual) … on (clé)}, une seule clé : la ligne présente est mise à jour,
     * incrémentée ou ignorée, la ligne absente insérée, dans une instruction atomique. Un conflit sur plusieurs clés
     * (le {@code on conflict} sans cible de PostgreSQL) s'écrit {@code insert … select … where not exists (…)} pour
     * chaque clé. Le compte de lignes est celui du contrat : 1 pour une ligne écrite, 0 pour une ligne ignorée. Voir la
     * réserve de concurrence en tête de classe.
     *
     * @throws SgbdNonPrisEnCharge pour un upsert qui renvoie une colonne : {@code merge} n'a pas de {@code returning}
     *                             que JDBC lise en résultat sur Oracle (sous-lot i-4)
     */
    @Override
    public String upsert(Upsert upsert) {
        upsert.renvoyee().ifPresent(colonne -> {
            throw new SgbdNonPrisEnCharge(Sgbd.ORACLE, "upsert de " + upsert.table() + " renvoyant " + colonne);
        });
        if (upsert.cles().size() > 1) {
            return insererSiAucuneCle(upsert);
        }
        StringBuilder sql = new StringBuilder("merge into ").append(upsert.table()).append(" cible using ")
                .append(source(upsert)).append(" on ").append(comparaison(upsert.cles().getFirst()));
        if (!upsert.affectations().isEmpty()) {
            sql.append(" when matched then update set ").append(upsert.affectations().stream()
                    .map(affectation -> "cible." + affectation.colonne() + " = " + (affectation.incrementee()
                            ? "cible." + affectation.colonne() + " + 1" : "source." + affectation.colonne()))
                    .collect(Collectors.joining(", ")));
        }
        List<String> colonnes = upsert.colonnes();
        return sql.append(" when not matched then insert (").append(String.join(", ", colonnes)).append(") values (")
                .append(colonnes.stream().map(colonne -> "source." + colonne).collect(Collectors.joining(", ")))
                .append(')').toString();
    }

    private static String insererSiAucuneCle(Upsert upsert) {
        List<String> colonnes = upsert.colonnes();
        return "insert into " + upsert.table() + " (" + String.join(", ", colonnes) + ") select "
                + colonnes.stream().map(colonne -> "source." + colonne).collect(Collectors.joining(", "))
                + " from " + source(upsert) + " where " + upsert.cles().stream()
                .map(cle -> "not exists (select 1 from " + upsert.table() + " cible where " + comparaison(cle) + ")")
                .collect(Collectors.joining(" and "));
    }

    /** Les valeurs reçues, nommées comme leurs colonnes; chaque paramètre écrit une seule fois. */
    private static String source(Upsert upsert) {
        List<String> colonnes = upsert.colonnes();
        StringBuilder valeurs = new StringBuilder();
        for (int rang = 0; rang < colonnes.size(); rang++) {
            if (rang > 0) {
                valeurs.append(", ");
            }
            valeurs.append(upsert.valeurs().get(rang)).append(" as ").append(colonnes.get(rang));
        }
        return "(select " + valeurs + " from dual) source";
    }

    private static String comparaison(List<String> cle) {
        return cle.stream().map(colonne -> "cible." + colonne + " = source." + colonne)
                .collect(Collectors.joining(" and ", "(", ")"));
    }
}
