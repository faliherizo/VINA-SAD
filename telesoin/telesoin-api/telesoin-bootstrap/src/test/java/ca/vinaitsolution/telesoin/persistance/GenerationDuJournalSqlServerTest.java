package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import com.zaxxer.hikari.HikariDataSource;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Outil, et non essai : rédige les fichiers 300 à 303 et 307 du journal SQL Server depuis l'historique PostgreSQL (US-609-g,
 * ADR-0228). Ne tourne que sur demande, après une migration PostgreSQL qui change le schéma métier :
 * <pre>
 * mvn -o -pl telesoin-bootstrap -am test -Dtest=GenerationDuJournalSqlServerTest \
 *     -Dsurefire.failIfNoSpecifiedTests=false -Dtelesoin.rediger-journal-sqlserver=true
 * </pre>
 * Les fichiers sont relus avant d'être versionnés : un changement de 300 à 303 est un changement du journal SQL Server,
 * qui ne se réécrit pas une fois appliqué — un changement de schéma postérieur s'y ajoute en 3xx, comme sur PostgreSQL.
 * {@code PariteDuSchemaSurLesDeuxSgbdTest} échoue tant que le journal SQL Server ne suit pas.
 */
@EssaiDIntegration
@EnabledIfSystemProperty(named = "telesoin.rediger-journal-sqlserver", matches = "true")
@DisplayName("Rédaction du schéma métier de SQL Server depuis l'historique PostgreSQL (outil, US-609-g)")
class GenerationDuJournalSqlServerTest {

    private static final Path SQL_SERVER = Path.of("src", "main", "resources", "db", "sqlserver");

    @Test
    void rediger() throws IOException {
        try (PostgreSQLContainer<?> reference = conteneur(); PostgreSQLContainer<?> demonstration = conteneur()) {
            reference.start();
            demonstration.start();
            try (HikariDataSource baseDeReference = migree(reference, "production");
                 HikariDataSource baseDeDemonstration = migree(demonstration, "demo")) {
                JdbcTemplate jdbcReference = new JdbcTemplate(baseDeReference);
                RedacteurDuJournalSqlServer redacteur = new RedacteurDuJournalSqlServer(
                        SchemaPostgres.lire(jdbcReference), RedacteurDuJournalSqlServer.tablesDesLotsPrecedents(
                                migrationsDesLotsPrecedents()));
                ecrire("300-schema-metier.sql", redacteur.tablesEtContraintes());
                ecrire("301-donnees-de-reference.sql", redacteur.donnees("301", jdbcReference, null, null, """
                        Données de référence du schéma métier sur SQL Server (US-609-g, ADR-0228) : ce que l'historique
                        PostgreSQL insère hors du contexte demo (référentiels, libellés, catalogue des modules, jours
                        fériés…), relevé sur une base migrée sans ce contexte. Le sel de pseudonymisation n'en est pas :
                        il est tiré à la migration (292)."""));
                ecrire("302-donnees-de-demonstration.sql", redacteur.donnees("302",
                        new JdbcTemplate(baseDeDemonstration), jdbcReference, "demo", """
                        Cohorte de démonstration sur SQL Server (US-609-g, ADR-0228), contexte demo seulement, comme sur
                        PostgreSQL : les lignes qu'une base migrée avec ce contexte a de plus que les données de
                        référence. Les instants y sont figés à la date de la rédaction (PostgreSQL les calcule à la
                        migration)."""));
                ecrire("303-cles-etrangeres-et-index.sql", redacteur.clesEtrangeresEtIndex());
                ecrire("307-descriptions-des-vues-analytiques.sql",
                        RedacteurDuJournalSqlServer.descriptionsDesVues(SchemaPostgres.descriptionsDesVues(jdbcReference)));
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

    private static String migrationsDesLotsPrecedents() throws IOException {
        try (Stream<Path> fichiers = Files.list(SQL_SERVER)) {
            return fichiers.filter(f -> f.getFileName().toString().matches("2\\d\\d-.*\\.sql")).sorted()
                    .map(GenerationDuJournalSqlServerTest::lire).collect(Collectors.joining("\n"));
        }
    }

    private static String lire(Path fichier) {
        try {
            return Files.readString(fichier);
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private static void ecrire(String fichier, String contenu) throws IOException {
        Files.writeString(SQL_SERVER.resolve(fichier), contenu);
    }

    static Set<String> fichiers() {
        return Set.of("300-schema-metier.sql", "301-donnees-de-reference.sql", "302-donnees-de-demonstration.sql",
                "303-cles-etrangeres-et-index.sql", "307-descriptions-des-vues-analytiques.sql");
    }
}
