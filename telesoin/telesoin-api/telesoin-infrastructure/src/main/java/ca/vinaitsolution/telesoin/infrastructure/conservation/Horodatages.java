package ca.vinaitsolution.telesoin.infrastructure.conservation;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

/** Les instants s'inscrivent en UTC, sans fuseau, comme dans le reste du schéma. */
final class Horodatages {

    private Horodatages() {
    }

    static LocalDateTime versBase(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    static Instant depuisBase(ResultSet ligne, String colonne) throws SQLException {
        LocalDateTime lu = ligne.getObject(colonne, LocalDateTime.class);
        return lu == null ? null : lu.toInstant(ZoneOffset.UTC);
    }
}
