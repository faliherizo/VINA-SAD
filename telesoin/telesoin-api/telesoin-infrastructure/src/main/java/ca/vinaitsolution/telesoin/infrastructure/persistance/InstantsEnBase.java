package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

/**
 * Les instants s'écrivent en base en {@code timestamp} sans fuseau, lus et écrits en UTC — la
 * convention de tout le schéma (« (UTC) » aux commentaires des colonnes).
 */
final class InstantsEnBase {

    private InstantsEnBase() {
    }

    static LocalDateTime versBase(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    static Instant lire(ResultSet ligne, String colonne) throws SQLException {
        return ligne.getObject(colonne, LocalDateTime.class).toInstant(ZoneOffset.UTC);
    }

    static Instant lireFacultatif(ResultSet ligne, String colonne) throws SQLException {
        LocalDateTime valeur = ligne.getObject(colonne, LocalDateTime.class);
        return valeur == null ? null : valeur.toInstant(ZoneOffset.UTC);
    }
}
