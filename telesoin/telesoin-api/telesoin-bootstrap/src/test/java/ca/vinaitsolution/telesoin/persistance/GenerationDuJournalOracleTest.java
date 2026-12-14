package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import com.zaxxer.hikari.HikariDataSource;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Outil, et non essai : rédige les fichiers 400 à 403 du journal Oracle depuis l'historique PostgreSQL (US-609-i-1,
 * ADR-0260), comme {@code GenerationDuJournalSqlServerTest} pour SQL Server. Ne tourne que sur demande :
 * <pre>
 * mvn -o -pl telesoin-bootstrap -am test -Dtest=GenerationDuJournalOracleTest \
 *     -Dsurefire.failIfNoSpecifiedTests=false -Dtelesoin.rediger-journal-oracle=true
 * </pre>
 * Les fichiers sont relus avant d'être versionnés; une fois appliqués, ils ne se réécrivent plus : un changement de
 * schéma postérieur s'ajoute en 4xx, comme sur PostgreSQL. {@code PariteDuSchemaSurOracleTest} échoue tant que le
 * journal Oracle ne suit pas.
 */
@EssaiDIntegration
@Tag(SurOracleReel.MARQUE)
@EnabledIfSystemProperty(named = "telesoin.rediger-journal-oracle", matches = "true")
@DisplayName("Rédaction du schéma métier d'Oracle depuis l'historique PostgreSQL (outil, US-609-i-1)")
class GenerationDuJournalOracleTest {

    private static final Path ORACLE = Path.of("src", "main", "resources", "db", "oracle");

    /** Créée par le fichier portable 251, commun à SQL Server et à Oracle. */
    private static final Set<String> TABLES_PORTABLES = Set.of("compteur_de_debit");

    /** Secrets tirés à la migration, propres à chaque base : jamais recopiés d'une base à l'autre. */
    private static final Set<String> SECRETS = Set.of("secret_de_pseudonymisation");

    @Test
    void rediger() throws IOException {
        try (PostgreSQLContainer<?> reference = conteneur(); PostgreSQLContainer<?> demonstration = conteneur()) {
            reference.start();
            demonstration.start();
            try (HikariDataSource baseDeReference = migree(reference, "production");
                 HikariDataSource baseDeDemonstration = migree(demonstration, "demo")) {
                JdbcTemplate jdbcReference = new JdbcTemplate(baseDeReference);
                RedacteurDuJournalOracle redacteur = new RedacteurDuJournalOracle(SchemaPostgres.lire(jdbcReference),
                        TABLES_PORTABLES, SECRETS);
                Files.createDirectories(ORACLE);
                ecrire("400-schema-metier.sql", redacteur.tablesEtContraintes());
                ecrire("401-donnees-de-reference.sql", redacteur.donnees("401", jdbcReference, null, null, """
                        Données de référence du schéma métier sur Oracle (US-609-i-1, ADR-0260) : ce que l'historique
                        PostgreSQL insère hors du contexte demo (référentiels, libellés, catalogue des modules, jours
                        fériés…), relevé sur une base migrée sans ce contexte. Le sel de pseudonymisation n'en est pas :
                        il est propre à chaque base (sous-lot i-3)."""));
                ecrire("402-donnees-de-demonstration.sql", redacteur.donnees("402",
                        new JdbcTemplate(baseDeDemonstration), jdbcReference, "demo", """
                        Cohorte de démonstration sur Oracle (US-609-i-1, ADR-0260), contexte demo seulement, comme sur
                        PostgreSQL : les lignes qu'une base migrée avec ce contexte a de plus que les données de
                        référence. Les instants y sont figés à la date de la rédaction (PostgreSQL les calcule à la
                        migration)."""));
                ecrire("403-cles-etrangeres-et-index.sql", redacteur.clesEtrangeresEtIndex());
                System.out.println(redacteur.releveDesChainesVides());
                assertThat(redacteur.tables()).isNotEmpty();
            }
        }
    }

    @SuppressWarnings("resource")
    private static PostgreSQLContainer<?> conteneur() {
        return new PostgreSQLContainer<>("postgres:16-alpine").withDatabaseName("telesoin")
                .withUsername("telesoin").withPassword("telesoin");
    }

    private static HikariDataSource migree(PostgreSQLContainer<?> conteneur, String contexte) {
        HikariDataSource source = new HikariDataSource();
        source.setJdbcUrl(conteneur.getJdbcUrl());
        source.setUsername(conteneur.getUsername());
        source.setPassword(conteneur.getPassword());
        liquibase.integration.spring.SpringLiquibase liquibase = new liquibase.integration.spring.SpringLiquibase();
        liquibase.setDataSource(source);
        liquibase.setChangeLog("classpath:db/changelog/db.changelog-master.yaml");
        liquibase.setContexts(contexte);
        liquibase.setResourceLoader(new DefaultResourceLoader());
        try {
            liquibase.afterPropertiesSet();
        } catch (Exception echec) {
            throw new IllegalStateException("Historique PostgreSQL non appliqué", echec);
        }
        return source;
    }

    private static void ecrire(String fichier, String contenu) throws IOException {
        Files.writeString(ORACLE.resolve(fichier), contenu);
    }
}
