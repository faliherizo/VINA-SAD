package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.ContexteSessionSqlServer;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.SourceDeDonneesCloisonnee;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSqlServer;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.TestExecutionListeners;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.MSSQLServerContainer;

/**
 * Socle des essais d'adaptateurs portés sur une <strong>vraie base SQL Server</strong> (US-609, ADR-0213).
 *
 * <p>SQL Server 2022, le moteur d'Azure SQL Managed Instance, dans l'image que {@code vhp-socle} épingle
 * ({@code ConteneursVhp.IMAGE_SQL_SERVER}). Un seul conteneur pour toute l'exécution, comme
 * {@link SurPostgresReel}. La base {@code telesoin} est créée vide, puis le journal Liquibase de SQL Server
 * ({@code db/sqlserver/db.changelog-sqlserver.yaml}) y crée le schéma entier, cohorte de démonstration comprise.
 *
 * <p>Les essais d'adaptateur construisent l'adaptateur porté sur la source de données d'ici, avec le dialecte SQL
 * Server, sans contexte Spring; l'application entière démarre sur ce même conteneur dans
 * {@code DemarrageSurSqlServerTest} (US-609-g). Marqués {@value #MARQUE} : la chaîne les exécute dans leur propre
 * tranche. Sans démon Docker, les classes sont ignorées.
 */
@EssaiDIntegration
@Tag(SurSqlServerReel.MARQUE)
@EnabledIf("dockerDisponible")
@TestExecutionListeners(listeners = ContexteDuConteneurEnService.class,
        mergeMode = TestExecutionListeners.MergeMode.MERGE_WITH_DEFAULTS)
public abstract class SurSqlServerReel {

    /** Marque JUnit des essais sur SQL Server : la tranche « sqlserver » de la chaîne d'intégration (ADR-0228). */
    public static final String MARQUE = "sqlserver";

    static final String IMAGE = "mcr.microsoft.com/mssql/server:2022-latest";
    static final String JOURNAL = "classpath:db/sqlserver/db.changelog-sqlserver.yaml";

    /* Compte jetable d'un conteneur d'essai, celui du contrat de cloisonnement (US-609-b) : pas un secret. */
    static final String COMPTE_APPLICATIF = "telesoin_app_essai";
    static final String MOT_DE_PASSE_APPLICATIF = "Essai_Cloisonnement_2026!";
    private static final CloisonnementDeLaBase CLOISONNEMENT = new CloisonnementDeLaBase(new ContexteSessionSqlServer());

    private static MSSQLServerContainer<?> sqlServer;
    private static HikariDataSource source;
    private static javax.sql.DataSource application;
    /** Rang du conteneur en service : augmente à chaque recréation, pour périmer les contextes Spring branchés sur l'ancien. */
    private static int generation;

    /** Rang du conteneur en service, après l'avoir recréé s'il a été arrêté. */
    static synchronized int generationEnService() {
        source();
        return generation;
    }

    public static boolean dockerDisponible() {
        return DockerClientFactory.instance().isDockerAvailable();
    }

    /**
     * Branche une application Spring sur ce conteneur, comme l'exploitation la branche (US-609-g) : connexion sous le
     * compte membre de {@code telesoin_application}, soumis à la Security Policy; migrations sous l'administrateur.
     * Pour les essais qui ne peuvent hériter de cette classe (une suite déjà écrite pour un autre SGBD).
     */
    public static void brancherLApplication(DynamicPropertyRegistry registre) {
        registre.add("spring.datasource.url", () -> {
            sourceApplicative();
            return adresseJdbc();
        });
        registre.add("spring.datasource.username", () -> COMPTE_APPLICATIF);
        registre.add("spring.datasource.password", () -> MOT_DE_PASSE_APPLICATIF);
        registre.add("spring.datasource.hikari.maximum-pool-size", () -> "6");
        registre.add("spring.datasource.hikari.minimum-idle", () -> "0");
        registre.add("spring.liquibase.url", SurSqlServerReel::adresseJdbc);
        registre.add("spring.liquibase.user", SurSqlServerReel::compteAdministrateur);
        registre.add("spring.liquibase.password", SurSqlServerReel::motDePasseAdministrateur);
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
            application = null;
        }
        if (source == null) {
            sqlServer = new MSSQLServerContainer<>(IMAGE).acceptLicense();
            sqlServer.start();
            generation++;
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
            // insensible ferait de « Élise » et « elise » une même clé. Confinement partiel, comme le fait
            // l'exploitation (natif sur Azure SQL) : les comptes de lecture analytique sont des utilisateurs contenus
            // de la base (Liquibase 293, ADR-0227).
            instruction.execute("exec sp_configure 'contained database authentication', 1; reconfigure;");
            instruction.execute("create database telesoin containment = partial collate French_100_CS_AS_SC_UTF8");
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

    /** Adresse JDBC de la base {@code telesoin}, sans compte : celle que reçoit l'adaptateur des comptes de lecture. */
    protected static String adresseJdbc() {
        source();
        return sqlServer.getJdbcUrl() + ";databaseName=telesoin;encrypt=false";
    }

    /**
     * Source de l'application, cloisonnée comme en service (US-609-f) : un compte de connexion membre du rôle
     * {@code telesoin_application} de la 270 — l'utilisateur que l'exploitation ajoute sur Azure SQL —, dont chaque
     * emprunt pose la portée de {@link #cloisonnementDeLApplication()}.
     */
    protected static synchronized javax.sql.DataSource sourceApplicative() {
        if (application == null) {
            new JdbcTemplate(source()).execute("""
                    if suser_id(N'%1$s') is null
                        create login %1$s with password = N'%2$s', check_policy = off;
                    if database_principal_id(N'%1$s') is null
                        create user %1$s for login %1$s;
                    alter role telesoin_application add member %1$s;
                    """.formatted(COMPTE_APPLICATIF, MOT_DE_PASSE_APPLICATIF));
            application = new SourceDeDonneesCloisonnee(sourceSous(COMPTE_APPLICATIF, MOT_DE_PASSE_APPLICATIF),
                    CLOISONNEMENT);
        }
        return application;
    }

    /** Compte de l'administrateur du conteneur : celui des migrations quand l'application démarre ici. */
    protected static String compteAdministrateur() {
        source();
        return sqlServer.getUsername();
    }

    protected static String motDePasseAdministrateur() {
        source();
        return sqlServer.getPassword();
    }

    /** Le cloisonnement de l'application sur SQL Server ({@code SESSION_CONTEXT}, ADR-0223). */
    protected static CloisonnementDeLaBase cloisonnementDeLApplication() {
        return CLOISONNEMENT;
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
