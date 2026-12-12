package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.GardeDuTransportVersLaBase;
import ca.vinaitsolution.telesoin.TransportVersLaBase;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * Devis 16.9 (ADR-0116), US-609-g — la garde du transport sur SQL Server 2022 réel, sous le compte de l'application.
 *
 * <p>Le compte membre de {@code telesoin_application} n'a aucun droit serveur ({@code VIEW SERVER STATE} non accordé) :
 * la garde lit pourtant l'état de chiffrement de sa propre connexion, par {@code CONNECTIONPROPERTY}. Le certificat du
 * conteneur est autosigné : la connexion chiffrée l'accepte d'office ({@code trustServerCertificate=true}), ce que la
 * garde refuse dans une adresse — l'adresse vérifiée lui est donc donnée à part, comme {@code TlsVersLaBaseTest} le
 * fait sur PostgreSQL.
 */
@DisplayName("Transport vers SQL Server : chiffrement lu sans droit serveur (Devis 16.9, US-609-g)")
class TransportVersSqlServerTest extends SurSqlServerReel {

    private static final String VERIFIEE = "jdbc:sqlserver://base:1433;databaseName=telesoin;encrypt=true";

    private static DriverManagerDataSource sousLApplication(String chiffrement) {
        sourceApplicative();
        return new DriverManagerDataSource(adresseJdbc().replace(";encrypt=false", chiffrement), COMPTE_APPLICATIF,
                MOT_DE_PASSE_APPLICATIF);
    }

    @Test
    @DisplayName("une connexion chiffrée passe la garde, sous un compte sans droit serveur")
    void connexionChiffree() {
        DriverManagerDataSource chiffree = sousLApplication(";encrypt=true;trustServerCertificate=true");

        assertThat(new JdbcTemplate(chiffree).queryForObject(
                "select count(*) from fn_my_permissions(null, 'SERVER') where permission_name = 'VIEW SERVER STATE'",
                Integer.class)).as("le compte de l'application n'a pas VIEW SERVER STATE").isZero();
        assertThatCode(() -> new GardeDuTransportVersLaBase(chiffree, List.of(VERIFIEE), true,
                TransportVersLaBase.SQL_SERVER).run(null)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("une connexion en clair refuse le démarrage, même derrière une adresse vérifiée")
    void connexionEnClair() {
        DriverManagerDataSource enClair = sousLApplication(";encrypt=false");

        assertThatThrownBy(() -> new GardeDuTransportVersLaBase(enClair, List.of(VERIFIEE), true,
                TransportVersLaBase.SQL_SERVER).run(null)).hasMessageContaining("TLS 1.2");
    }

    @Test
    @DisplayName("l'adresse réelle du conteneur, qui accepte tout certificat, est refusée avant toute connexion")
    void adresseSansVerification() {
        String adresse = adresseJdbc().replace(";encrypt=false", ";encrypt=true;trustServerCertificate=true");

        // Source sans adresse : la garde refuse sur l'adresse seule, sans jamais ouvrir de connexion.
        assertThatThrownBy(() -> new GardeDuTransportVersLaBase(new DriverManagerDataSource(), List.of(adresse),
                true, TransportVersLaBase.SQL_SERVER).run(null)).hasMessageContaining("trustServerCertificate");
    }
}
