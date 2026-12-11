package ca.vinaitsolution.telesoin.infrastructure.sgbd;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * SQL Server et Azure SQL : UUID en {@code uniqueidentifier}, que le pilote Microsoft rend en texte. La valeur passe
 * donc dans les deux sens par sa forme textuelle canonique, que SQL Server convertit sans perte (vérifié par
 * {@code ContratDuDialecteSql} sur SQL Server réel). {@code getObject(…, UUID.class)}, partout dans les adaptateurs
 * PostgreSQL, n'est pas un appel portable. Bornes en {@code offset … rows fetch next … rows only} (norme SQL:2008),
 * derrière un {@code order by} obligatoire. Upserts en {@code merge … with (holdlock)} (US-609-e).
 */
public final class DialecteSqlServer implements DialecteSql {

    @Override
    public Sgbd sgbd() {
        return Sgbd.SQL_SERVER;
    }

    @Override
    public Object versBase(UUID valeur) {
        return valeur == null ? null : valeur.toString();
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

    /**
     * {@code merge … with (holdlock)} : sans le verrou de plage, deux écritures simultanées de la même clé passeraient
     * toutes deux la branche « absente » et la seconde heurterait la clé unique — constaté sur SQL Server réel pour les
     * sessions (ADR-0224). Le {@code merge} lit la cible sous verrous de mise à jour, incompatibles entre eux : les
     * écritures concurrentes d'une clé se suivent au lieu de s'interbloquer. Un conflit sur plusieurs clés (le
     * {@code on conflict} sans cible de PostgreSQL) se compare clé par clé, en {@code or}.
     */
    @Override
    public String upsert(Upsert upsert) {
        List<String> colonnes = upsert.colonnes();
        StringBuilder sql = new StringBuilder("merge ").append(upsert.table())
                .append(" with (holdlock) as cible using (select ")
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
