package ca.vinaitsolution.telesoin.infrastructure.sgbd;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;

/**
 * PostgreSQL : type {@code uuid} natif, que le pilote lie et lit tel quel; bornes en {@code limit … offset …}, le
 * texte que les adaptateurs écrivaient avant le portage (US-609-d), à l'octet près.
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
}
