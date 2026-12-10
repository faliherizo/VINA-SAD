package ca.vinaitsolution.telesoin.infrastructure.sgbd;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;

/** PostgreSQL : type {@code uuid} natif, que le pilote lie et lit tel quel. */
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
    public UUID lireUuid(ResultSet ligne, String colonne) throws SQLException {
        return ligne.getObject(colonne, UUID.class);
    }
}
