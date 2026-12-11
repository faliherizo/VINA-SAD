package ca.vinaitsolution.telesoin.hebergement;

import static ca.vinaitsolution.telesoin.hebergement.BacASableDHebergement.DEMARRAGE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.GardeDuTransportVersLaBase;
import ca.vinaitsolution.telesoin.TransportVersLaBase;
import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import ca.vinaitsolution.telesoin.hebergement.BacASableDHebergement.CertificatsDEssai;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.jdbc.datasource.DelegatingDataSource;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.Transferable;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * TLS entre l'API et PostgreSQL (Devis 16.9, ADR-0116, US-473) : la base de la pile ({@code outils/sauvegarde}),
 * démarrée avec {@code TELESOIN_BD_TLS=actif} et le certificat d'essai produit par le script livré.
 */
@EssaiDIntegration
@Testcontainers(disabledWithoutDocker = true)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DisplayName("TLS vérifié (verify-full) entre l'API et PostgreSQL, clair refusé (Devis 16.9, ADR-0116)")
class TlsVersLaBaseTest {

    private Network reseau;
    private GenericContainer<?> outillage;
    private GenericContainer<?> base;
    private Path autorite;
    private Path autreAutorite;

    @BeforeAll
    @SuppressWarnings("resource") // arrêtés en fin de classe
    void demarrer() throws Exception {
        reseau = Network.newNetwork();
        outillage = BacASableDHebergement.outillage(reseau);
        outillage.start();
        CertificatsDEssai certificats = BacASableDHebergement.certificats(outillage, "base");
        autorite = Files.createTempFile("autorite-base", ".crt");
        Files.write(autorite, certificats.autorite());
        CertificatsDEssai autres = BacASableDHebergement.certificats(outillage, "base");
        autreAutorite = Files.createTempFile("autre-autorite", ".crt");
        Files.write(autreAutorite, autres.autorite());
        base = new GenericContainer<>(BacASableDHebergement.imageDeLaBase()).withNetwork(reseau).withNetworkAliases("base")
                .withEnv("POSTGRES_USER", "telesoin").withEnv("POSTGRES_PASSWORD", "essai-tls")
                .withEnv("POSTGRES_DB", "telesoin").withEnv("TELESOIN_BD_TLS", "actif")
                .withCopyToContainer(Transferable.of(certificats.certificat(), 0644), "/certificats/public.crt")
                .withCopyToContainer(Transferable.of(certificats.cle(), 0644), "/certificats/private.key")
                .withExposedPorts(5432)
                .waitingFor(Wait.forLogMessage(".*database system is ready to accept connections.*", 2)
                        .withStartupTimeout(DEMARRAGE));
        base.start();
    }

    @AfterAll
    void arreter() throws Exception {
        for (GenericContainer<?> conteneur : new GenericContainer<?>[] {base, outillage}) {
            if (conteneur != null) {
                conteneur.stop();
            }
        }
        if (reseau != null) {
            reseau.close();
        }
        for (Path fichier : new Path[] {autorite, autreAutorite}) {
            if (fichier != null) {
                Files.deleteIfExists(fichier);
            }
        }
    }

    private String adresse(String parametres) {
        return "jdbc:postgresql://localhost:" + base.getMappedPort(5432) + "/telesoin?" + parametres;
    }

    private Connection connexion(String parametres) throws SQLException {
        return DriverManager.getConnection(adresse(parametres), "telesoin", "essai-tls");
    }

    @Test
    @DisplayName("verify-full contre l'autorité de la base : connexion chiffrée en TLS 1.2 ou 1.3")
    void chiffreeEtVerifiee() throws SQLException {
        try (Connection connexion = connexion("sslmode=verify-full&sslrootcert=" + autorite);
             Statement instruction = connexion.createStatement();
             ResultSet resultat = instruction.executeQuery(
                     "select ssl, version from pg_stat_ssl where pid = pg_backend_pid()")) {
            resultat.next();
            assertThat(resultat.getBoolean(1)).isTrue();
            assertThat(resultat.getString(2)).isIn("TLSv1.2", "TLSv1.3");
        }
    }

    @Test
    @DisplayName("une connexion en clair est rejetée par la base elle-même")
    void clairRefuse() {
        assertThatThrownBy(() -> connexion("sslmode=disable").close()).isInstanceOf(SQLException.class)
                .hasMessageContaining("no encryption");
    }

    @Test
    @DisplayName("un certificat d'une autre autorité est refusé par le client (verify-full)")
    void autreAutoriteRefusee() {
        assertThatThrownBy(() -> connexion("sslmode=verify-full&sslrootcert=" + autreAutorite).close())
                .isInstanceOf(SQLException.class);
    }

    @Test
    @DisplayName("TLS 1.1 est refusé par la base (ssl_min_protocol_version)")
    void tls11Refuse() throws Exception {
        ExecResult sonde = outillage.execInContainer("sh", "-c", "echo | openssl s_client -connect base:5432 "
                + "-starttls postgres -tls1_1 -cipher DEFAULT:@SECLEVEL=0 2>&1");
        ExecResult moderne = outillage.execInContainer("sh", "-c", "echo | openssl s_client -connect base:5432 "
                + "-starttls postgres -tls1_2 -brief 2>&1");

        assertThat(sonde.getStdout()).doesNotContain("CONNECTION ESTABLISHED").containsIgnoringCase("alert");
        assertThat(moderne.getStdout()).contains("CONNECTION ESTABLISHED");
    }

    @Test
    @DisplayName("la garde laisse démarrer sur verify-full chiffré, et refuse une adresse sans vérification du nom")
    void garde() {
        String verifiee = adresse("sslmode=verify-full&sslrootcert=" + autorite);
        String requise = adresse("sslmode=require");

        assertThatCode(() -> new GardeDuTransportVersLaBase(new DriverManagerDataSource(verifiee, "telesoin",
                "essai-tls"), List.of(verifiee), true,
                TransportVersLaBase.POSTGRESQL).run(null)).doesNotThrowAnyException();
        assertThatThrownBy(() -> new GardeDuTransportVersLaBase(new DriverManagerDataSource(requise, "telesoin",
                "essai-tls"), List.of(requise), true,
                TransportVersLaBase.POSTGRESQL).run(null)).hasMessageContaining("verify-full");
    }

    @Test
    @DisplayName("la garde lit le TLS de la connexion même sous le rôle applicatif endossé (ADR-0090, ADR-0114)")
    void gardeSousLeRoleApplicatif() throws SQLException {
        try (Connection admin = connexion("sslmode=verify-full&sslrootcert=" + autorite);
             Statement instruction = admin.createStatement()) {
            instruction.execute("create role role_applicatif_tls nologin");
            instruction.execute("create role execution_tls login password 'essai-execution'");
            instruction.execute("grant role_applicatif_tls to execution_tls");
        }
        String verifiee = adresse("sslmode=verify-full&sslrootcert=" + autorite);
        DataSource sousLeRole = new DelegatingDataSource(new DriverManagerDataSource(verifiee, "execution_tls",
                "essai-execution")) {
            @Override
            public Connection getConnection() throws SQLException {
                Connection connexion = super.getConnection();
                try (Statement role = connexion.createStatement()) {
                    role.execute("select set_config('role', 'role_applicatif_tls', false)");
                }
                return connexion;
            }
        };

        assertThatCode(() -> new GardeDuTransportVersLaBase(sousLeRole, List.of(verifiee), true,
                TransportVersLaBase.POSTGRESQL).run(null))
                .doesNotThrowAnyException();
        try (Connection connexion = sousLeRole.getConnection(); Statement instruction = connexion.createStatement();
             ResultSet resultat = instruction.executeQuery("select current_user")) {
            resultat.next();
            assertThat(resultat.getString(1)).isEqualTo("role_applicatif_tls");
        }
    }
}
