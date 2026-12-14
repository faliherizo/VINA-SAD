package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteOracle;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.time.Duration;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;

/**
 * Socle des essais sur une <strong>vraie base Oracle Database 23ai</strong> (US-609-i-1, ADR-0260).
 *
 * <p>Oracle Database Free, dans l'image {@value #IMAGE} (la variante « faststart » porte une base déjà créée : une
 * minute de démarrage au lieu de cinq). Un seul conteneur pour toute l'exécution, comme {@link SurSqlServerReel}. Le
 * compte {@value #PROPRIETAIRE}, que l'image crée dans la base enfichable {@code FREEPDB1}, porte le schéma; le journal
 * Liquibase d'Oracle ({@value #JOURNAL}) y crée les tables, les données de référence et la cohorte de démonstration.
 *
 * <p>Le conteneur est piloté par {@link GenericContainer} : le module {@code oracle-free} de Testcontainers 1.20.4,
 * la version de la nomenclature du projet, n'est pas dans le dépôt Maven du poste (ADR-0257), et l'image se suffit
 * d'une attente sur son message de disponibilité.
 *
 * <p>Marqués {@value #MARQUE}, et <strong>sur demande seulement</strong> ({@link OracleSurDemande}) : la classe ne
 * s'exécute que si {@code telesoin.essais.groupes} nomme {@value #MARQUE} sur la ligne de commande. Les tranches
 * d'intégration de PostgreSQL, qui sélectionnent la marque {@code integration} sans écarter {@value #MARQUE}, les
 * voient donc ignorées, comme la construction locale sans profil : aucune ne télécharge l'image de plusieurs
 * gigaoctets.
 */
@EssaiDIntegration
@Tag(SurOracleReel.MARQUE)
@ExtendWith(OracleSurDemande.class)
public abstract class SurOracleReel {

    /** Marque JUnit des essais sur Oracle : leur étape de la chaîne d'intégration (proposée, inventaire 21). */
    public static final String MARQUE = "oracle";

    static final String IMAGE = "gvenzl/oracle-free:23-slim-faststart";
    static final String JOURNAL = "classpath:db/oracle/db.changelog-oracle.yaml";

    /* Comptes jetables d'un conteneur d'essai : pas des secrets. */
    static final String PROPRIETAIRE = "telesoin";
    private static final String MOT_DE_PASSE = "Essai_Oracle_2026";
    private static final int PORT = 1521;

    private static GenericContainer<?> oracle;
    private static HikariDataSource source;

    /** Source de données du propriétaire du schéma, journal d'Oracle appliqué. */
    @SuppressWarnings("resource") // conteneur et pool de la JVM, arrêtés à sa sortie (Ryuk pour le conteneur)
    protected static synchronized HikariDataSource source() {
        if (source == null) {
            oracle = new GenericContainer<>(IMAGE)
                    .withEnv("ORACLE_PASSWORD", MOT_DE_PASSE)
                    .withEnv("APP_USER", PROPRIETAIRE)
                    .withEnv("APP_USER_PASSWORD", MOT_DE_PASSE)
                    .withExposedPorts(PORT)
                    .waitingFor(Wait.forLogMessage(".*DATABASE IS READY TO USE!.*\\n", 1)
                            .withStartupTimeout(Duration.ofMinutes(5)));
            oracle.start();
            HikariConfig reglages = new HikariConfig();
            reglages.setJdbcUrl(adresseJdbc());
            reglages.setUsername(PROPRIETAIRE);
            reglages.setPassword(MOT_DE_PASSE);
            reglages.setMaximumPoolSize(10);
            source = new HikariDataSource(reglages);
            migrer(source);
        }
        return source;
    }

    /** Adresse JDBC de la base enfichable {@code FREEPDB1}. */
    protected static String adresseJdbc() {
        if (oracle == null) {
            source();
        }
        return "jdbc:oracle:thin:@//" + oracle.getHost() + ":" + oracle.getMappedPort(PORT) + "/FREEPDB1";
    }

    /**
     * Branche une application Spring sur ce conteneur. Un seul compte au sous-lot i-1 : le propriétaire du schéma,
     * pour l'application comme pour les migrations. Le compte d'exécution séparé arrive avec la VPD (sous-lot i-2).
     */
    public static void brancherLApplication(DynamicPropertyRegistry registre) {
        registre.add("spring.datasource.url", () -> {
            source();
            return adresseJdbc();
        });
        registre.add("spring.datasource.username", () -> PROPRIETAIRE);
        registre.add("spring.datasource.password", () -> MOT_DE_PASSE);
        registre.add("spring.datasource.hikari.maximum-pool-size", () -> "6");
        registre.add("spring.datasource.hikari.minimum-idle", () -> "0");
        registre.add("spring.liquibase.url", SurOracleReel::adresseJdbc);
        registre.add("spring.liquibase.user", () -> PROPRIETAIRE);
        registre.add("spring.liquibase.password", () -> MOT_DE_PASSE);
    }

    static void migrer(HikariDataSource cible) {
        liquibase.integration.spring.SpringLiquibase liquibase = new liquibase.integration.spring.SpringLiquibase();
        liquibase.setDataSource(cible);
        liquibase.setChangeLog(JOURNAL);
        liquibase.setResourceLoader(new DefaultResourceLoader());
        try {
            liquibase.afterPropertiesSet();
        } catch (Exception echec) {
            throw new IllegalStateException("Journal Liquibase d'Oracle non appliqué", echec);
        }
    }

    public JdbcTemplate jdbc() {
        return new JdbcTemplate(source());
    }

    public DialecteSql dialecte() {
        return new DialecteOracle();
    }
}
