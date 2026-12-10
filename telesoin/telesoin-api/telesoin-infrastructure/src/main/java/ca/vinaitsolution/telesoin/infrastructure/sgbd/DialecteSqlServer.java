package ca.vinaitsolution.telesoin.infrastructure.sgbd;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;

/**
 * SQL Server et Azure SQL : UUID en {@code uniqueidentifier}, que le pilote Microsoft rend en texte. La valeur passe
 * donc dans les deux sens par sa forme textuelle canonique, que SQL Server convertit sans perte (vérifié par
 * {@code ContratDuDialecteSql} sur SQL Server réel). {@code getObject(…, UUID.class)}, partout dans les adaptateurs
 * PostgreSQL, n'est pas un appel portable.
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
}
