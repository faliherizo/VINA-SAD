package ca.vinaitsolution.telesoin.infrastructure.sgbd;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;

/**
 * Port : ce qui diffère d'un SGBD à l'autre pour tous les adaptateurs à la fois (ADR-0213).
 *
 * <p>Calqué sur {@code ca.vinaitsolution.vhp.persistance.api.DialecteSql} de {@code vhp-socle} (mêmes noms, même
 * contrat pour les UUID), pour que l'adoption de {@code vhp-persistance} se réduise à un changement de paquet. Le
 * SQL propre à un module ne vit pas ici, mais dans son adaptateur ({@link SqlParSgbd}). Toutes les implantations
 * passent la même suite de contrat, sur leur SGBD réel.
 */
public interface DialecteSql {

    Sgbd sgbd();

    /** Valeur à lier pour une colonne UUID ({@code uuid} PostgreSQL, {@code uniqueidentifier} SQL Server). */
    Object versBase(UUID valeur);

    /** L'UUID de cette colonne, ou {@code null} si la colonne est nulle, comme le reste de {@link ResultSet}. */
    UUID lireUuid(ResultSet ligne, String colonne) throws SQLException;

    /** La version de cette instruction pour le SGBD de ce dialecte. */
    default String instruction(SqlParSgbd sql) {
        return sql.pour(sgbd());
    }
}
