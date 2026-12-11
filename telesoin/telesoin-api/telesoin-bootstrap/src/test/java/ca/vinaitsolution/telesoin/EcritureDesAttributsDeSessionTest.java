package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialectePostgres;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSqlServer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.session.jdbc.JdbcIndexedSessionRepository;

/** L'écriture des attributs de session suit le dialecte du SGBD servi (ADR-0224); son effet réel : ContratDesSessionsPartagees. */
@DisplayName("Écriture des attributs de session, par SGBD")
class EcritureDesAttributsDeSessionTest {

    @Test
    @DisplayName("PostgreSQL : insert … on conflict, l'instruction de la bibliothèque")
    void postgres() {
        JdbcIndexedSessionRepository magasin = mock(JdbcIndexedSessionRepository.class);

        new EcritureDesAttributsDeSession(new DialectePostgres()).customize(magasin);

        verify(magasin).setCreateSessionAttributeQuery(argThat(sql -> sql.contains("ON CONFLICT (SESSION_PRIMARY_ID, "
                + "ATTRIBUTE_NAME)") && sql.contains("%TABLE_NAME%_ATTRIBUTES")));
    }

    @Test
    @DisplayName("SQL Server : merge sous holdlock")
    void sqlServer() {
        JdbcIndexedSessionRepository magasin = mock(JdbcIndexedSessionRepository.class);

        new EcritureDesAttributsDeSession(new DialecteSqlServer()).customize(magasin);

        verify(magasin).setCreateSessionAttributeQuery(argThat(sql ->
                sql.startsWith("MERGE INTO %TABLE_NAME%_ATTRIBUTES WITH (HOLDLOCK)")));
    }

    @Test
    @DisplayName("exige un dialecte")
    void dialecteExige() {
        assertThatThrownBy(() -> new EcritureDesAttributsDeSession(null)).isInstanceOf(NullPointerException.class);
        assertThat(EcritureDesAttributsDeSession.ECRIRE_UN_ATTRIBUT.nom()).isEqualTo("écrire un attribut de session");
    }
}
