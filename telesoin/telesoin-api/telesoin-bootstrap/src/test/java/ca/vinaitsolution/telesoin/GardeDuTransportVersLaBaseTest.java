package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.infrastructure.sgbd.Sgbd;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

/** Les cas sur une vraie base : {@code TlsVersLaBaseTest} (PostgreSQL), {@code TransportVersSqlServerTest}. */
@DisplayName("Garde du transport vers la base (Devis 16.9, ADR-0116)")
class GardeDuTransportVersLaBaseTest {

    private static final String VERIFIEE = "jdbc:postgresql://base:5432/telesoin?sslmode=verify-full&sslrootcert=/c/ca.crt";
    private static final String CHIFFREE = "jdbc:sqlserver://base:1433;databaseName=telesoin;encrypt=true";

    private static DataSource source(ResultSet resultat) throws Exception {
        DataSource source = mock(DataSource.class);
        Connection connexion = mock(Connection.class);
        Statement instruction = mock(Statement.class);
        when(source.getConnection()).thenReturn(connexion);
        when(connexion.createStatement()).thenReturn(instruction);
        when(instruction.executeQuery(org.mockito.ArgumentMatchers.anyString())).thenReturn(resultat);
        return source;
    }

    private static DataSource source(boolean ssl, String version) throws Exception {
        ResultSet resultat = mock(ResultSet.class);
        when(resultat.next()).thenReturn(version != null);
        when(resultat.getBoolean(1)).thenReturn(ssl);
        when(resultat.getString(2)).thenReturn(version);
        return source(resultat);
    }

    /* Les réglages appliqués par le pilote, tels que DatabaseMetaData.getURL() les rend. */
    private static DataSource sqlServer(String reglages) throws Exception {
        java.sql.DatabaseMetaData description = mock(java.sql.DatabaseMetaData.class);
        when(description.getURL()).thenReturn(reglages);
        java.sql.Connection connexion = mock(java.sql.Connection.class);
        when(connexion.getMetaData()).thenReturn(description);
        DataSource source = mock(DataSource.class);
        when(source.getConnection()).thenReturn(connexion);
        return source;
    }

    private static GardeDuTransportVersLaBase garde(DataSource source, String adresse, TransportVersLaBase transport) {
        return new GardeDuTransportVersLaBase(source, List.of(adresse), true, transport);
    }

    @Test
    @DisplayName("hors exigence, rien n'est vérifié")
    void sansExigence() throws Exception {
        DataSource source = mock(DataSource.class);
        GardeDuTransportVersLaBase garde = new GardeDuTransportVersLaBase(source, List.of("jdbc:h2:mem:x"), false,
                TransportVersLaBase.POSTGRESQL);
        garde.run(null);
        verifyNoInteractions(source);
        assertThat(garde.getOrder()).isEqualTo(Integer.MIN_VALUE);
    }

    @Test
    @DisplayName("chaque SGBD a son transport, choisi par la configuration")
    void parSgbd() {
        assertThat(TransportVersLaBase.pour(Sgbd.POSTGRESQL)).isEqualTo(TransportVersLaBase.POSTGRESQL);
        assertThat(TransportVersLaBase.pour(Sgbd.SQL_SERVER)).isEqualTo(TransportVersLaBase.SQL_SERVER);
        assertThat(TransportVersLaBase.pour(Sgbd.ORACLE)).isEqualTo(TransportVersLaBase.ORACLE);
    }

    @Nested
    @DisplayName("PostgreSQL")
    class SurPostgres {

        private final TransportVersLaBase transport = TransportVersLaBase.POSTGRESQL;

        @Test
        @DisplayName("seule une adresse verify-full est admise, paramètre placé où que ce soit")
        void adresses() {
            assertThat(transport.verifieLeNom(VERIFIEE)).isTrue();
            assertThat(transport.verifieLeNom("jdbc:postgresql://b/t?sslrootcert=x&SSLMODE=verify-full")).isTrue();
            assertThat(transport.verifieLeNom("jdbc:postgresql://b/t?sslmode=verify-ca")).isFalse();
            assertThat(transport.verifieLeNom("jdbc:postgresql://b/t")).isFalse();
        }

        @Test
        @DisplayName("une adresse sans vérification du nom refuse le démarrage, avant toute connexion")
        void adresseRefusee() throws Exception {
            DataSource source = mock(DataSource.class);
            assertThatThrownBy(() -> garde(source, "jdbc:postgresql://b/t?sslmode=require", transport).run(null))
                    .hasMessageContaining("sslmode=verify-full");
            verifyNoInteractions(source);
        }

        @Test
        @DisplayName("le protocole est lu sous le compte de connexion, dans une transaction annulée qui rend son rôle")
        void lectureSousLeCompteDeConnexion() throws Exception {
            DataSource source = source(true, "TLSv1.3");
            Connection connexion = source.getConnection();
            when(connexion.getAutoCommit()).thenReturn(true);
            Statement instruction = connexion.createStatement();

            garde(source, VERIFIEE, transport).run(null);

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
                assertThatThrownBy(() -> garde(source, VERIFIEE, transport).run(null)).hasMessageContaining("TLS 1.2");
            }
            garde(source(true, "TLSv1.2"), VERIFIEE, transport).run(null);
        }
    }

    @Nested
    @DisplayName("SQL Server")
    class SurSqlServer {

        private final TransportVersLaBase transport = TransportVersLaBase.SQL_SERVER;

        @Test
        @DisplayName("encrypt=true ou strict, sans certificat accepté d'office ni protocole ancien imposé")
        void adresses() {
            assertThat(transport.verifieLeNom(CHIFFREE)).isTrue();
            assertThat(transport.verifieLeNom("jdbc:sqlserver://b;ENCRYPT=strict;databaseName=t")).isTrue();
            assertThat(transport.verifieLeNom(CHIFFREE + ";hostNameInCertificate=*.base")).isTrue();
            assertThat(transport.verifieLeNom(CHIFFREE + ";trustServerCertificate=true")).isFalse();
            assertThat(transport.verifieLeNom(CHIFFREE + ";sslProtocol=TLSv1.1")).isFalse();
            assertThat(transport.verifieLeNom(CHIFFREE + ";sslProtocol=TLSv1")).isFalse();
            assertThat(transport.verifieLeNom("jdbc:sqlserver://b;databaseName=t;encrypt=false")).isFalse();
            assertThat(transport.verifieLeNom("jdbc:sqlserver://b;databaseName=t")).isFalse();
        }

        @Test
        @DisplayName("une adresse qui accepte tout certificat refuse le démarrage, en disant quoi changer")
        void adresseRefusee() {
            assertThatThrownBy(() -> garde(mock(DataSource.class), CHIFFREE + ";trustServerCertificate=true",
                    transport).run(null)).hasMessageContaining("encrypt=true").hasMessageContaining("trustServerCertificate");
        }

        @Test
        @DisplayName("le chiffrement se lit dans les réglages appliqués par le pilote; en clair ou illisible, refus")
        void chiffrementDeLaConnexion() throws Exception {
            DataSource chiffree = sqlServer("jdbc:sqlserver://b:1433;trustServerCertificate=false;encrypt=True;"
                    + "databaseName=t;");
            garde(chiffree, CHIFFREE, transport).run(null);
            verify(chiffree.getConnection()).close();
            for (DataSource source : List.of(sqlServer("jdbc:sqlserver://b:1433;encrypt=False;databaseName=t;"),
                    sqlServer(null))) {
                assertThatThrownBy(() -> garde(source, CHIFFREE, transport).run(null)).hasMessageContaining("TLS 1.2");
            }
        }
    }

    @Nested
    @DisplayName("Oracle")
    class SurOracle {

        private static final String TCPS = "jdbc:oracle:thin:@tcps://base:2484/FREEPDB1";

        private final TransportVersLaBase transport = TransportVersLaBase.ORACLE;

        private static DataSource oracle(String protocole) throws Exception {
            ResultSet resultat = mock(ResultSet.class);
            when(resultat.next()).thenReturn(protocole != null);
            when(resultat.getString(1)).thenReturn(protocole);
            return source(resultat);
        }

        @Test
        @DisplayName("tcps, en adresse courte ou en descripteur, sans désactiver la vérification du nom")
        void adresses() {
            assertThat(transport.verifieLeNom(TCPS)).isTrue();
            assertThat(transport.verifieLeNom("jdbc:oracle:thin:@(DESCRIPTION=(ADDRESS=(PROTOCOL = TCPS)(HOST=b)"
                    + "(PORT=2484))(CONNECT_DATA=(SERVICE_NAME=t)))")).isTrue();
            assertThat(transport.verifieLeNom(TCPS + "?oracle.net.ssl_server_dn_match=true")).isTrue();
            assertThat(transport.verifieLeNom(TCPS + "?oracle.net.ssl_server_dn_match=false")).isFalse();
            assertThat(transport.verifieLeNom("jdbc:oracle:thin:@(DESCRIPTION=(ADDRESS=(PROTOCOL=TCPS)(HOST=b))"
                    + "(SECURITY=(SSL_SERVER_DN_MATCH=OFF)))")).isFalse();
            assertThat(transport.verifieLeNom("jdbc:oracle:thin:@//base:1521/FREEPDB1")).isFalse();
            assertThat(transport.verifieLeNom("jdbc:oracle:thin:@(DESCRIPTION=(ADDRESS=(PROTOCOL=TCP)(HOST=b)))"))
                    .isFalse();
        }

        @Test
        @DisplayName("une adresse en clair refuse le démarrage avant toute connexion, en disant quoi changer")
        void adresseRefusee() {
            DataSource source = mock(DataSource.class);
            assertThatThrownBy(() -> garde(source, "jdbc:oracle:thin:@//base:1521/FREEPDB1", transport).run(null))
                    .hasMessageContaining("tcps").hasMessageContaining("ssl_server_dn_match");
            verifyNoInteractions(source);
        }

        @Test
        @DisplayName("le chiffrement se lit dans le contexte de la session; tcp ou illisible, refus")
        void chiffrementDeLaConnexion() throws Exception {
            DataSource chiffree = oracle("TCPS");
            garde(chiffree, TCPS, transport).run(null);
            verify(chiffree.getConnection().createStatement())
                    .executeQuery("select sys_context('USERENV', 'NETWORK_PROTOCOL') from dual");
            verify(chiffree.getConnection()).close();
            for (DataSource source : List.of(oracle("tcp"), oracle(null))) {
                assertThatThrownBy(() -> garde(source, TCPS, transport).run(null)).hasMessageContaining("TLS 1.2");
            }
        }
    }
}
