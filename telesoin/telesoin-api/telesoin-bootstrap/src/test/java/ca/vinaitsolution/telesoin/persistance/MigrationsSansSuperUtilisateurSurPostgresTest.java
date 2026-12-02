package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.analytique.CompteDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.GenerateurDeMotsDePasse;
import ca.vinaitsolution.telesoin.domain.analytique.MotDePasseDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.NomDeCompteDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.RegistreDesComptesDeLecture;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import liquibase.Liquibase;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Migrations sans super-utilisateur, comme sur Azure Database for PostgreSQL – Flexible Server (ADR-0133, ADR-0134,
 * US-518). Le super-utilisateur du conteneur joue la plateforme de Microsoft, et ne sert qu'à poser ce qu'Azure pose
 * lui-même : le rôle {@code azure_pg_admin} et l'administrateur du serveur, {@code NOSUPERUSER INHERIT CREATEDB
 * CREATEROLE}, membre de ce rôle. Tout le reste se joue sous cet administrateur : la création de la base, le compte
 * d'exécution (script livré, ADR-0114), toutes les migrations Liquibase, puis l'application, sous le compte d'exécution.
 *
 * <p>Le rôle {@code azure_pg_admin} est modélisé <strong>sans aucun</strong> rôle prédéfini ({@code pg_monitor},
 * {@code pg_signal_backend}…) : l'essai vaut donc pour le cas le plus strict, quels que soient ceux qu'Azure lui
 * accorde réellement. Ni extension, ni {@code ALTER SYSTEM}, ni attribut réservé n'est exigé : la liste à déclarer dans
 * {@code azure.extensions} est vide.
 */
@EssaiDIntegration
@SpringBootTest
@ActiveProfiles("test-postgres")
@EnabledIf("dockerDisponible")
@DirtiesContext
@DisplayName("Migrations et application sans super-utilisateur, comme sur Azure Flexible Server (ADR-0134)")
class MigrationsSansSuperUtilisateurSurPostgresTest {

    private static final String ADMINISTRATEUR = "telesoin_admin";
    private static final String MOT_DE_PASSE = "administrateur-d-essai";
    private static final String BASE = "telesoin";
    private static PostgreSQLContainer<?> serveur;

    @Autowired private JdbcTemplate jdbc;
    @Autowired private CloisonnementDeLaBase cloisonnement;
    @Autowired private RegistreDesComptesDeLecture registre;
    @Autowired private GenerateurDeMotsDePasse generateur;

    static boolean dockerDisponible() {
        return DockerClientFactory.instance().isDockerAvailable();
    }

    @SuppressWarnings("resource") // arrêté par Ryuk
    private static synchronized PostgreSQLContainer<?> serveur() {
        if (serveur == null) {
            PostgreSQLContainer<?> demarre = new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("plateforme").withUsername("plateforme").withPassword("plateforme");
            demarre.start();
            try {
                commeAzure(demarre);
                ExecResult compte = CompteDExecutionDEssai.jouer(demarre,
                        new CompteDExecutionDEssai.Proprietaire(ADMINISTRATEUR, BASE, MOT_DE_PASSE),
                        CompteDExecutionDEssai.COMPTE, CompteDExecutionDEssai.MOT_DE_PASSE);
                if (compte.getExitCode() != 0) {
                    throw new IllegalStateException("compte d'exécution non créé : " + compte.getStderr());
                }
            } catch (Exception echec) {
                throw new IllegalStateException(echec);
            }
            serveur = demarre;
        }
        return serveur;
    }

    /** Ce que la plateforme pose (super-utilisateur), puis ce que l'administrateur fait lui-même (sans l'être). */
    private static void commeAzure(PostgreSQLContainer<?> serveur) throws SQLException {
        try (Connection plateforme = DriverManager.getConnection(serveur.getJdbcUrl(), serveur.getUsername(),
                serveur.getPassword()); Statement sql = plateforme.createStatement()) {
            sql.execute("create role azure_pg_admin nologin nosuperuser");
            sql.execute("create role " + ADMINISTRATEUR + " login nosuperuser inherit createdb createrole noreplication "
                    + "nobypassrls password '" + MOT_DE_PASSE + "' in role azure_pg_admin");
        }
        try (Connection administrateur = DriverManager.getConnection(serveur.getJdbcUrl(), ADMINISTRATEUR,
                MOT_DE_PASSE); Statement sql = administrateur.createStatement()) {
            sql.execute("create database " + BASE);
        }
    }

    private static String adresse(String base) {
        return serveur().getJdbcUrl().replace("/plateforme", "/" + base);
    }

    @DynamicPropertySource
    static void commeEnProduction(DynamicPropertyRegistry registre) {
        registre.add("spring.datasource.url", () -> adresse(BASE));
        registre.add("spring.datasource.username", () -> CompteDExecutionDEssai.COMPTE);
        registre.add("spring.datasource.password", () -> CompteDExecutionDEssai.MOT_DE_PASSE);
        registre.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        registre.add("spring.datasource.hikari.maximum-pool-size", () -> "4");
        registre.add("spring.liquibase.url", () -> adresse(BASE));
        registre.add("spring.liquibase.user", () -> ADMINISTRATEUR);
        registre.add("spring.liquibase.password", () -> MOT_DE_PASSE);
        registre.add("spring.liquibase.driver-class-name", () -> "org.postgresql.Driver");
        registre.add("telesoin.cloisonnement.compte-d-execution-separe", () -> "true");
    }

    private static Connection commeAdministrateur() throws SQLException {
        return DriverManager.getConnection(adresse(BASE), ADMINISTRATEUR, MOT_DE_PASSE);
    }

    private static List<String> lire(Connection connexion, String requete) throws SQLException {
        List<String> lus = new ArrayList<>();
        try (Statement sql = connexion.createStatement(); ResultSet lignes = sql.executeQuery(requete)) {
            while (lignes.next()) {
                lus.add(lignes.getString(1));
            }
        }
        return lus;
    }

    @Test
    @DisplayName("toutes les migrations sont jouées par un administrateur qui n'est pas super-utilisateur")
    void toutesLesMigrationsSansSuperUtilisateur() throws Exception {
        try (Connection administrateur = commeAdministrateur()) {
            assertThat(lire(administrateur, "select rolsuper || '/' || rolcreatedb || '/' || rolcreaterole || '/' "
                    + "|| rolbypassrls from pg_roles where rolname = current_user")).containsExactly("false/true/true/false");
            Liquibase liquibase = new Liquibase("db/changelog/db.changelog-master.yaml",
                    new ClassLoaderResourceAccessor(), DatabaseFactory.getInstance()
                    .findCorrectDatabaseImplementation(new JdbcConnection(administrateur)));
            assertThat(liquibase.listUnrunChangeSets(null, null)).as("migrations restées en attente").isEmpty();
            assertThat(lire(administrateur, "select count(*) from databasechangelog").getFirst()).isNotEqualTo("0");
            assertThat(lire(administrateur, "select string_agg(distinct pg_get_userbyid(relowner), ',') from pg_class "
                    + "where relnamespace in (select oid from pg_namespace where nspname in ('public', 'analytique'))"))
                    .as("propriétaire de tous les objets").containsExactly(ADMINISTRATEUR);
        }
    }

    @Test
    @DisplayName("aucune extension n'est requise : azure.extensions reste vide (plpgsql est intégré)")
    void aucuneExtension() throws SQLException {
        try (Connection administrateur = commeAdministrateur()) {
            assertThat(lire(administrateur, "select extname from pg_extension")).containsExactly("plpgsql");
        }
    }

    @Test
    @DisplayName("l'application démarre et écrit sous le compte d'exécution, qui ne possède rien")
    void applicationSousLeCompteDExecution() {
        String compte = cloisonnement.contourner(MotifDeContournement.EXPLOITATION, () -> jdbc.queryForObject(
                "select session_user || '/' || current_user", String.class));

        assertThat(compte).isEqualTo(CompteDExecutionDEssai.COMPTE + "/telesoin_application");
    }

    @Test
    @DisplayName("les fonctions du propriétaire qui créent et révoquent des rôles marchent sans super-utilisateur")
    void comptesDeLectureSansSuperUtilisateur() throws SQLException {
        IdentifiantEtablissement ici = IdentifiantEtablissement.capitaleNationale();
        MotDePasseDeLecture motDePasse = generateur.generer();
        CompteDeLecture compte = CompteDeLecture.accorde(NomDeCompteDeLecture.pour(ici, UUID.randomUUID().toString()
                .substring(0, 8)), ici, "exploitation.essai", Instant.parse("2026-11-26T14:00:00Z"));
        cloisonnement.contourner(MotifDeContournement.EXPLOITATION, () -> {
            registre.ouvrir(compte, motDePasse);
            return null;
        });

        try (Connection lecteur = DriverManager.getConnection(adresse(BASE), compte.nom().valeur(), motDePasse.valeur())) {
            assertThat(lire(lecteur, "select count(*) >= 0 from analytique.demandes")).containsExactly("t");
            Boolean revoque = cloisonnement.contourner(MotifDeContournement.EXPLOITATION,
                    () -> registre.revoquer(compte.nom(), "exploitation.essai", Instant.parse("2026-11-26T15:00:00Z")));
            assertThat(revoque).isTrue();
        }
        try (Connection administrateur = commeAdministrateur()) {
            assertThat(lire(administrateur, "select rolcanlogin from pg_roles where rolname = '" + compte.nom().valeur()
                    + "'")).containsExactly("f");
        }
    }

    @Test
    @DisplayName("rejoué sans super-utilisateur, le script remet le compte en conformité, mais refuse un attribut qu'un super-utilisateur a accordé")
    void scriptSansSuperUtilisateur() throws Exception {
        CompteDExecutionDEssai.Proprietaire administrateur =
                new CompteDExecutionDEssai.Proprietaire(ADMINISTRATEUR, BASE, MOT_DE_PASSE);
        try (Connection sql = commeAdministrateur(); Statement instruction = sql.createStatement()) {
            instruction.execute("alter role " + CompteDExecutionDEssai.COMPTE + " createdb");
        }
        assertThat(CompteDExecutionDEssai.jouer(serveur(), administrateur, CompteDExecutionDEssai.COMPTE,
                CompteDExecutionDEssai.MOT_DE_PASSE).getExitCode()).isZero();
        try (Connection plateforme = DriverManager.getConnection(serveur().getJdbcUrl(), serveur().getUsername(),
                serveur().getPassword()); Statement instruction = plateforme.createStatement()) {
            instruction.execute("alter role " + CompteDExecutionDEssai.COMPTE + " bypassrls");
            try {
                ExecResult refus = CompteDExecutionDEssai.jouer(serveur(), administrateur, CompteDExecutionDEssai.COMPTE,
                        CompteDExecutionDEssai.MOT_DE_PASSE);
                assertThat(refus.getExitCode()).isNotZero();
                assertThat(refus.getStderr()).contains("BYPASSRLS");
            } finally {
                instruction.execute("alter role " + CompteDExecutionDEssai.COMPTE + " nobypassrls");
            }
        }
        try (Connection sql = commeAdministrateur()) {
            assertThat(lire(sql, "select rolcreatedb || '/' || rolbypassrls from pg_roles where rolname = '"
                    + CompteDExecutionDEssai.COMPTE + "'")).containsExactly("false/false");
        }
    }
}
