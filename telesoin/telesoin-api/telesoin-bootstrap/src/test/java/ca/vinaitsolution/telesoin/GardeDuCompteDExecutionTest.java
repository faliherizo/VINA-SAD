package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import javax.sql.DataSource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Les refus, sur PostgreSQL réel : {@code ComptesDeLaBaseSeparesSurPostgresTest}. */
@DisplayName("Garde du compte d'exécution (Devis 18.11, ADR-0114)")
class GardeDuCompteDExecutionTest {

    @Test
    @DisplayName("sans séparation exigée (poste de développement), rien n'est vérifié")
    void sansExigence() throws Exception {
        DataSource source = mock(DataSource.class);
        GardeDuCompteDExecution garde = new GardeDuCompteDExecution(source, false);

        garde.run(null);

        verifyNoInteractions(source);
        assertThat(garde.getOrder()).isEqualTo(Integer.MIN_VALUE);
    }

    @Test
    @DisplayName("une autre base que PostgreSQL n'a pas ces droits : rien n'est vérifié")
    void horsPostgres() throws Exception {
        DataSource source = mock(DataSource.class);
        Connection connexion = mock(Connection.class);
        DatabaseMetaData metadonnees = mock(DatabaseMetaData.class);
        when(source.getConnection()).thenReturn(connexion);
        when(connexion.getMetaData()).thenReturn(metadonnees);
        when(metadonnees.getDatabaseProductName()).thenReturn("H2");

        new GardeDuCompteDExecution(source, true).run(null);

        verify(connexion, never()).createStatement();
        verify(connexion).close();
    }
}
