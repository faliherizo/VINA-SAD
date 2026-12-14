package ca.vinaitsolution.telesoin.infrastructure.sgbd;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.sql.Types;
import org.hibernate.dialect.DatabaseVersion;
import org.hibernate.dialect.OracleDialect;
import org.hibernate.engine.jdbc.dialect.spi.DialectResolutionInfo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * US-609-i-1 (ADR-0260) — la validation d'Hibernate tient un {@code clob} d'Oracle pour le {@code varchar} qu'attend
 * une entité : les {@code text} de PostgreSQL sans longueur deviennent des {@code clob} au-delà de 4 000 octets.
 */
@DisplayName("Dialecte Hibernate d'Oracle : varchar et clob équivalents à la validation")
class DialecteHibernateOracleTest {

    private final DialecteHibernateOracle dialecte = new DialecteHibernateOracle();

    @Test
    @DisplayName("un clob trouvé satisfait un varchar attendu, en caractères nationaux compris")
    void texteLongEnClob() {
        assertThat(dialecte).isInstanceOf(OracleDialect.class);
        assertThat(dialecte.equivalentTypes(Types.VARCHAR, Types.CLOB)).isTrue();
        assertThat(dialecte.equivalentTypes(Types.VARCHAR, Types.NCLOB)).isTrue();
        assertThat(dialecte.equivalentTypes(Types.NVARCHAR, Types.CLOB)).isTrue();
        assertThat(dialecte.equivalentTypes(Types.NVARCHAR, Types.NCLOB)).isTrue();
    }

    @Test
    @DisplayName("le reste suit Oracle : même type, et rien d'autre ne s'ajoute (ni l'inverse, ni le binaire)")
    void resteInchange() {
        assertThat(dialecte.equivalentTypes(Types.INTEGER, Types.INTEGER)).isTrue();
        assertThat(dialecte.equivalentTypes(Types.CLOB, Types.VARCHAR)).isFalse();
        assertThat(dialecte.equivalentTypes(Types.VARCHAR, Types.BLOB)).isFalse();
        assertThat(dialecte.equivalentTypes(Types.CHAR, Types.CLOB)).isFalse();
        assertThat(dialecte.equivalentTypes(Types.VARBINARY, Types.CLOB)).isFalse();
    }

    @Test
    @DisplayName("résolu par Hibernate depuis la connexion : la version lue est celle de la base")
    void resoluDepuisLaConnexion() {
        DialectResolutionInfo info = mock(DialectResolutionInfo.class);
        when(info.makeCopyOrDefault(org.mockito.ArgumentMatchers.any())).thenReturn(DatabaseVersion.make(23, 6));
        when(info.getDatabaseMajorVersion()).thenReturn(23);
        when(info.getDatabaseMinorVersion()).thenReturn(6);

        assertThat(new DialecteHibernateOracle(info).getVersion().getDatabaseMajorVersion()).isEqualTo(23);
    }
}
