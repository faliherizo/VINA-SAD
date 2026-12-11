package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.sql.SQLException;
import java.util.Set;
import java.util.stream.Stream;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;

/**
 * Reconnaît, dans un refus d'intégrité, celui d'un index unique (ADR-0229) : c'est le seul qu'un adaptateur traduise
 * en refus métier; un refus de contrainte de vérification ou de clé étrangère reste une erreur de programmation.
 * Hibernate ne classe pas toujours le refus (son genre reste « autre » sur PostgreSQL) : la cause JDBC fait donc foi,
 * par l'état SQL normalisé {@code 23505} (PostgreSQL, H2) ou par les erreurs 2601 et 2627 de SQL Server, qui ne
 * distingue l'unicité que par son code propre sous l'état générique {@code 23000}.
 */
final class ViolationDUnicite {

    private static final String ETAT_UNICITE = "23505";
    private static final Set<Integer> ERREURS_UNICITE_SQL_SERVER = Set.of(2601, 2627);

    private ViolationDUnicite() {
    }

    static boolean est(DataIntegrityViolationException refus) {
        return Stream.<Throwable>iterate(refus, cause -> cause != null, Throwable::getCause)
                .anyMatch(ViolationDUnicite::estUneUnicite);
    }

    private static boolean estUneUnicite(Throwable cause) {
        return cause instanceof DuplicateKeyException
                || cause instanceof SQLException sql && (ETAT_UNICITE.equals(sql.getSQLState())
                        || ERREURS_UNICITE_SQL_SERVER.contains(sql.getErrorCode()));
    }
}
