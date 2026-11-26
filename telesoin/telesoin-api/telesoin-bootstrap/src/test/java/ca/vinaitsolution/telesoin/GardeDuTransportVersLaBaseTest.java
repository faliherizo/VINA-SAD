package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

/** Les cas sur une vraie base : {@code TlsVersLaBaseTest}. */
@DisplayName("Garde du transport vers la base (Devis 16.9, ADR-0116)")
class GardeDuTransportVersLaBaseTest {

    private static final String VERIFIEE = "jdbc:postgresql://base:5432/telesoin?sslmode=verify-full&sslrootcert=/c/ca.crt";

    private static DataSource source(boolean ssl, String version) throws Exception {
        DataSource source = mock(DataSource.class);
        Connection connexion = mock(Connection.class);
        Statement instruction = mock(Statement.class);
        ResultSet resultat = mock(ResultSet.class);
        when(source.getConnection()).thenReturn(connexion);
        when(connexion.createStatement()).thenReturn(instruction);
        when(instruction.executeQuery(org.mockito.ArgumentMatchers.anyString())).thenReturn(resultat);
        when(resultat.next()).thenReturn(version != null);
        when(resultat.getBoolean(1)).thenReturn(ssl);
        when(resultat.getString(2)).thenReturn(version);
        return source;
    }

    @Test
    @DisplayName("hors exigence, rien n'est vérifié")
    void sansExigence() throws Exception {
        DataSource source = mock(DataSource.class);
        GardeDuTransportVersLaBase garde = new GardeDuTransportVersLaBase(source, List.of("jdbc:h2:mem:x"), false);
        garde.run(null);
        verifyNoInteractions(source);
        assertThat(garde.getOrder()).isEqualTo(Integer.MIN_VALUE);
    }

    @Test
    @DisplayName("seule une adresse verify-full est admise, paramètre placé où que ce soit")
    void adresses() {
        assertThat(GardeDuTransportVersLaBase.verifieLeNom(VERIFIEE)).isTrue();
        assertThat(GardeDuTransportVersLaBase.verifieLeNom("jdbc:postgresql://b/t?sslrootcert=x&SSLMODE=verify-full"))
                .isTrue();
        assertThat(GardeDuTransportVersLaBase.verifieLeNom("jdbc:postgresql://b/t?sslmode=verify-ca")).isFalse();
        assertThat(GardeDuTransportVersLaBase.verifieLeNom("jdbc:postgresql://b/t")).isFalse();
        assertThat(GardeDuTransportVersLaBase.verifieLeNom(null)).isFalse();
    }

    @Test
    @DisplayName("le protocole est lu sous le compte de connexion, dans une transaction annulée qui rend son rôle")
    void lectureSousLeCompteDeConnexion() throws Exception {
        DataSource source = source(true, "TLSv1.3");
        Connection connexion = source.getConnection();
        when(connexion.getAutoCommit()).thenReturn(true);
        Statement instruction = connexion.createStatement();

        new GardeDuTransportVersLaBase(source, List.of(VERIFIEE), true).run(null);

        InOrder ordre = inOrder(connexion, instruction);
        ordre.verify(connexion).setAutoCommit(false);
        ordre.verify(instruction).execute("set local role none");
        ordre.verify(instruction).executeQuery("select ssl, version from pg_stat_ssl where pid = pg_backend_pid()");
        ordre.verify(connexion).rollback();
        ordre.verify(connexion).setAutoCommit(true);
        verify(connexion).close();
    }

    @Test
    @DisplayName("une connexion non chiffrée, d'un protocole ancien ou sans ligne refuse le démarrage")
    void connexionsRefusees() throws Exception {
        for (DataSource source : List.of(source(false, "TLSv1.3"), source(true, "TLSv1.1"), source(true, null))) {
            assertThatThrownBy(() -> new GardeDuTransportVersLaBase(source, List.of(VERIFIEE), true).run(null))
                    .hasMessageContaining("TLS 1.2");
        }
        new GardeDuTransportVersLaBase(source(true, "TLSv1.2"), List.of(VERIFIEE), true).run(null);
    }
}
