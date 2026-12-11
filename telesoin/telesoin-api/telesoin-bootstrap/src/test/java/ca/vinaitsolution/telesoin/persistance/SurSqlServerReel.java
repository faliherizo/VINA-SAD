package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSqlServer;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.MSSQLServerContainer;

/**
 * Socle des essais d'adaptateurs portés sur une <strong>vraie base SQL Server</strong> (US-609, ADR-0213).
 *
 * <p>SQL Server 2022, le moteur d'Azure SQL Managed Instance, dans l'image que {@code vhp-socle} épingle
 * ({@code ConteneursVhp.IMAGE_SQL_SERVER}). Un seul conteneur pour toute l'exécution, comme
 * {@link SurPostgresReel}. La base {@code telesoin} est créée vide, puis le journal Liquibase de SQL Server
 * ({@code db/sqlserver/db.changelog-sqlserver.yaml}) y crée les tables des modules portés, et elles seules.
 *
 * <p>Pas de contexte Spring : l'application entière ne démarre pas encore sur SQL Server (les modules non portés
 * gardent leur SQL PostgreSQL). Chaque essai construit l'adaptateur porté sur la source de données d'ici, avec le
 * dialecte SQL Server. Sans démon Docker, les classes sont ignorées.
 */
@EssaiDIntegration
@EnabledIf("dockerDisponible")
public abstract class SurSqlServerReel {

    static final String IMAGE = "mcr.microsoft.com/mssql/server:2022-latest";
    static final String JOURNAL = "classpath:db/sqlserver/db.changelog-sqlserver.yaml";

    private static MSSQLServerContainer<?> sqlServer;
    private static HikariDataSource source;

    static boolean dockerDisponible() {
        return DockerClientFactory.instance().isDockerAvailable();
    }

    /**
     * Source de données sur la base {@code telesoin}, schéma des modules portés appliqué.
     *
     * <p>Un conteneur arrêté entre deux classes est recréé : SQL Server réclame deux gigaoctets, et la machine
     * virtuelle de Docker, partagée avec les autres conteneurs d'une passe complète, peut l'abattre faute de
     * mémoire — la classe suivante trouverait sinon un pool sans serveur et échouerait trente secondes par essai.
     */
    @SuppressWarnings("resource") // conteneur et pool de la JVM, arrêtés à sa sortie (Ryuk pour le conteneur)
    protected static synchronized HikariDataSource source() {
        if (source != null && !sqlServer.isRunning()) {
            source.close();
            source = null;
        }
        if (source == null) {
            sqlServer = new MSSQLServerContainer<>(IMAGE).acceptLicense();
            sqlServer.start();
            creerLaBase();
            HikariConfig reglages = new HikariConfig();
            reglages.setJdbcUrl(sqlServer.getJdbcUrl() + ";databaseName=telesoin;encrypt=false");
            reglages.setUsername(sqlServer.getUsername());
            reglages.setPassword(sqlServer.getPassword());
            reglages.setMaximumPoolSize(10);
            source = new HikariDataSource(reglages);
            migrer(source);
        }
        return source;
    }

    private static void creerLaBase() {
        try (Connection connexion = sqlServer.createConnection("");
             Statement instruction = connexion.createStatement()) {
            // Classement sensible aux accents et à la casse, comme les comparaisons de PostgreSQL : un classement
            // insensible ferait de « Élise » et « elise » une même clé.
            instruction.execute("create database telesoin collate French_100_CS_AS_SC_UTF8");
        } catch (SQLException echec) {
            throw new IllegalStateException("Base telesoin non créée sur SQL Server", echec);
        }
    }

    /**
     * Source de données sur la base {@code telesoin} sous un autre compte de connexion que celui de l'administrateur,
     * créé par l'essai : la connexion de l'application, soumise aux droits de son rôle.
     */
    protected static HikariDataSource sourceSous(String utilisateur, String motDePasse) {
        source();
        HikariConfig reglages = new HikariConfig();
        reglages.setJdbcUrl(sqlServer.getJdbcUrl() + ";databaseName=telesoin;encrypt=false");
        reglages.setUsername(utilisateur);
        reglages.setPassword(motDePasse);
        reglages.setMaximumPoolSize(4);
        return new HikariDataSource(reglages);
    }

    static void migrer(HikariDataSource cible) {
        liquibase.integration.spring.SpringLiquibase liquibase = new liquibase.integration.spring.SpringLiquibase();
        liquibase.setDataSource(cible);
        liquibase.setChangeLog(JOURNAL);
        liquibase.setResourceLoader(new DefaultResourceLoader());
        try {
            liquibase.afterPropertiesSet();
        } catch (Exception echec) {
            throw new IllegalStateException("Journal Liquibase de SQL Server non appliqué", echec);
        }
    }

    /** Arrête le conteneur comme le ferait un manque de mémoire de Docker; réservé à l'essai de reprise. */
    static synchronized void arreterLeConteneur() {
        source();
        sqlServer.stop();
    }

    public JdbcTemplate jdbc() {
        return new JdbcTemplate(source());
    }

    public DialecteSql dialecte() {
        return new DialecteSqlServer();
    }
}
