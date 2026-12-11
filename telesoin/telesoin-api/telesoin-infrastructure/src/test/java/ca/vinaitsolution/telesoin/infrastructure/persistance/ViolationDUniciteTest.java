package ca.vinaitsolution.telesoin.infrastructure.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;

@DisplayName("Reconnaissance d'un refus d'index unique, quel que soit le SGBD")
class ViolationDUniciteTest {

    private static DataIntegrityViolationException refus(Throwable cause) {
        return new DataIntegrityViolationException("refus", cause);
    }

    @Test
    @DisplayName("l'état SQL 23505 (PostgreSQL, H2) est une unicité")
    void etatNormalise() {
        assertThat(ViolationDUnicite.est(refus(new SQLException("doublon", "23505")))).isTrue();
    }

    @Test
    @DisplayName("les erreurs 2601 et 2627 de SQL Server sont des unicités")
    void erreursSqlServer() {
        assertThat(ViolationDUnicite.est(refus(new SQLException("index", "23000", 2601)))).isTrue();
        assertThat(ViolationDUnicite.est(refus(new SQLException("contrainte", "23000", 2627)))).isTrue();
    }

    @Test
    @DisplayName("la traduction de Spring en clé dupliquée est une unicité")
    void cleDupliquee() {
        assertThat(ViolationDUnicite.est(new DuplicateKeyException("doublon"))).isTrue();
    }

    @Test
    @DisplayName("une clé étrangère, une vérification ou un refus sans cause JDBC ne sont pas des unicités")
    void autresRefus() {
        assertThat(ViolationDUnicite.est(refus(new SQLException("étrangère", "23503")))).isFalse();
        assertThat(ViolationDUnicite.est(refus(new SQLException("vérification", "23000", 547)))).isFalse();
        assertThat(ViolationDUnicite.est(refus(new IllegalStateException("autre")))).isFalse();
        assertThat(ViolationDUnicite.est(refus(null))).isFalse();
    }
}
