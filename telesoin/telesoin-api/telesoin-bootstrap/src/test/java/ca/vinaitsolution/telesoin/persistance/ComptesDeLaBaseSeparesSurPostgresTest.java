package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.GardeDuCompteDExecution;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Critère 18.11 (ADR-0114, US-470) : l'application entière s'exécute sous un compte qui ne possède rien, les
 * migrations sous le propriétaire du schéma. La base est neuve : le script crée le compte avant les migrations, puis
 * il est rejoué après elles, comme sur une base existante.
 */
@EssaiDIntegration
@SpringBootTest
@ActiveProfiles("test-postgres")
@EnabledIf("dockerDisponible")
@DirtiesContext
@DisplayName("Compte d'exécution séparé du propriétaire du schéma (Devis 18.11, ADR-0114)")
class ComptesDeLaBaseSeparesSurPostgresTest {

    private static final String DROITS_INSUFFISANTS = "42501";
    private static PostgreSQLContainer<?> base;

    @Autowired private JdbcTemplate jdbc;
    @Autowired private DataSource source;
    @Autowired private CloisonnementDeLaBase cloisonnement;
    @Autowired private DepotEtablissements etablissements;

    static boolean dockerDisponible() {
        return DockerClientFactory.instance().isDockerAvailable();
    }

    @SuppressWarnings("resource") // arrêté par Ryuk
    private static synchronized PostgreSQLContainer<?> base() {
        if (base == null) {
            base = new PostgreSQLContainer<>("postgres:16-alpine").withDatabaseName("telesoin")
                    .withUsername("telesoin").withPassword("telesoin");
            base.start();
            try {
                CompteDExecutionDEssai.creer(base);
            } catch (Exception echec) {
                throw new IllegalStateException(echec);
            }
        }
        return base;
    }

    @DynamicPropertySource
    static void deuxComptes(DynamicPropertyRegistry registre) {
        registre.add("spring.datasource.url", () -> base().getJdbcUrl());
        registre.add("spring.datasource.username", () -> CompteDExecutionDEssai.COMPTE);
        registre.add("spring.datasource.password", () -> CompteDExecutionDEssai.MOT_DE_PASSE);
        registre.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        registre.add("spring.datasource.hikari.maximum-pool-size", () -> "4");
        registre.add("spring.liquibase.url", () -> base().getJdbcUrl());
        registre.add("spring.liquibase.user", () -> base().getUsername());
        registre.add("spring.liquibase.password", () -> base().getPassword());
        registre.add("spring.liquibase.driver-class-name", () -> "org.postgresql.Driver");
        registre.add("telesoin.cloisonnement.compte-d-execution-separe", () -> "true");
    }

    private static String etatSql(String instruction) throws SQLException {
        try (Connection connexion = CompteDExecutionDEssai.connexion(base());
             Statement execution = connexion.createStatement()) {
            execution.execute(instruction);
            return "ADMISE";
        } catch (SQLException refus) {
            return refus.getSQLState();
        }
    }

    @Test
    @DisplayName("l'application démarre, lit et écrit un établissement sous le compte d'exécution")
    void applicationSousLeCompteDExecution() {
        IdentifiantEtablissement code = new IdentifiantEtablissement("T-SEPARE");
        cloisonnement.contourner(MotifDeContournement.EXPLOITATION, () -> {
            etablissements.enregistrer(Etablissement.inscrire(code, "Établissement séparé", "essai", Instant.now()));
            return null;
        });

        String compte = cloisonnement.restreindreA(code, () -> jdbc.queryForObject(
                "select session_user || '/' || current_user from etablissement where code = ?", String.class,
                code.code()));

        assertThat(compte).isEqualTo("telesoin_execution/telesoin_application");
    }

    @Test
    @DisplayName("même sous le contournement « migration », la connexion de l'application ne rend aucun droit du propriétaire")
    void migrationSansDroitDuProprietaire() {
        assertThatThrownBy(() -> cloisonnement.contourner(MotifDeContournement.MIGRATION, () -> {
            jdbc.execute("alter table usager disable row level security");
            return null;
        })).rootCause().hasMessageContaining("must be owner");
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"create table essai (a int)", "create temporary table usager (a int)",
        "create schema essai", "create role essai", "create database essai", "create function essai() returns int "
        + "language sql as 'select 1'", "alter table usager add column essai int", "drop table journal_utilisation",
        "alter table usager disable row level security", "alter table usager owner to telesoin_execution",
        "drop policy cloisonnement_par_etablissement on usager",
        "create policy essai on usager using (true)",
        "create or replace function telesoin_contournement_admis() returns boolean language sql as 'select true'",
        "create or replace function journal_en_ajout_seul() returns trigger language plpgsql as 'begin return new; end'",
        "truncate journal_utilisation", "set role telesoin", "set session_replication_role = replica",
        "alter role telesoin_execution superuser", "grant telesoin to telesoin_execution",
        "update databasechangelog set md5sum = null", "select sel from secret_de_pseudonymisation"})
    @DisplayName("le compte d'exécution ne modifie ni le schéma, ni ses protections, ni ses droits")
    void refusFauteDeDroits(String instruction) throws SQLException {
        assertThat(etatSql(instruction)).isEqualTo(DROITS_INSUFFISANTS);
    }

    @Test
    @DisplayName("aucun déclencheur d'aucune table n'est désactivable : les tables en ajout seul le restent")
    void aucunDeclencheurDesactivable() throws SQLException {
        List<String> declencheurs = jdbc.queryForList("select format('alter table %s disable trigger %I', tgrelid::regclass, "
                + "tgname) from pg_trigger where not tgisinternal", String.class);
        List<String> admis = new ArrayList<>();
        for (String instruction : declencheurs) {
            if (!DROITS_INSUFFISANTS.equals(etatSql(instruction))) {
                admis.add(instruction);
            }
        }

        assertThat(declencheurs).hasSizeGreaterThan(50);
        assertThat(admis).isEmpty();
    }

    @Test
    @DisplayName("chaque table protégée de la suppression ou de la modification par un déclencheur reste sans troncature possible")
    void aucuneTableTroncable() throws SQLException {
        List<String> tables = jdbc.queryForList("select distinct tgrelid::regclass::text from pg_trigger where not tgisinternal",
                String.class);
        for (String table : tables) {
            assertThat(etatSql("truncate " + table + " cascade")).as(table).isEqualTo(DROITS_INSUFFISANTS);
        }
    }

    @Test
    @DisplayName("le journal d'utilisation refuse modification et suppression sous le compte d'exécution")
    void journalEnAjoutSeul() throws SQLException {
        try (Connection connexion = CompteDExecutionDEssai.connexion(base());
             Statement execution = connexion.createStatement()) {
            execution.execute("select set_config('telesoin.contournement', 'ordonnanceur', false)");
            execution.execute("insert into journal_utilisation (id, etablissement, auteur, acte, survenu_a, duree_ms, reussi) "
                    + "values (gen_random_uuid(), 'T-AJOUT', 'essai', 'CONSULTER_COHORTE', now(), 1, true)");
            for (String instruction : List.of("update journal_utilisation set reussi = not reussi",
                    "delete from journal_utilisation")) {
                assertThatThrownBy(() -> execution.execute(instruction)).as(instruction)
                        .hasMessageContaining("en ajout seul");
            }
        }
    }

    @Test
    @DisplayName("la garde nomme les droits en trop du propriétaire, et laisse passer le compte d'exécution")
    void garde() {
        DataSource proprietaire = new DriverManagerDataSource(base().getJdbcUrl(), base().getUsername(),
                base().getPassword());

        assertThatThrownBy(() -> new GardeDuCompteDExecution(proprietaire, true).run(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("« telesoin »").hasMessageContaining("super-utilisateur")
                .hasMessageContaining("propriété du schéma").hasMessageContaining("tables temporaires");
        assertThatCode(() -> new GardeDuCompteDExecution(source, true).run(null)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("rejoué sur la base migrée, le script retire une appartenance au propriétaire et garde les droits de l'application")
    void remiseEnConformite() throws Exception {
        try (Connection proprietaire = DriverManager.getConnection(base().getJdbcUrl(), base().getUsername(),
                base().getPassword()); Statement execution = proprietaire.createStatement()) {
            execution.execute("grant telesoin to telesoin_execution");
            execution.execute("alter role telesoin_execution createrole");
        }
        assertThatThrownBy(() -> new GardeDuCompteDExecution(source, true).run(null))
                .hasMessageContaining("propriété du schéma").hasMessageContaining("création de rôles");

        CompteDExecutionDEssai.creer(base());

        assertThatCode(() -> new GardeDuCompteDExecution(source, true).run(null)).doesNotThrowAnyException();
        assertThat(etatSql("select count(*) from usager")).isEqualTo("ADMISE");
    }

    @Test
    @DisplayName("le script refuse le propriétaire pour compte, un mot de passe absent, ou celui du propriétaire")
    void refusDuScript() throws Exception {
        for (String[] cas : new String[][] {{"telesoin", "autre"}, {"telesoin_execution", "''"},
            {"telesoin_execution", "telesoin"}}) {
            ExecResult resultat = CompteDExecutionDEssai.jouer(base(), cas[0], cas[1]);
            assertThat(resultat.getExitCode()).as(resultat.getStderr()).isEqualTo(64);
        }
        assertThat(etatSql("select 1")).isEqualTo("ADMISE");
    }

    @Test
    @DisplayName("le script refuse un compte qui possède déjà des objets, et ne change rien")
    void refusDUnCompteProprietaireDObjets() throws Exception {
        try (Connection proprietaire = DriverManager.getConnection(base().getJdbcUrl(), base().getUsername(),
                base().getPassword()); Statement execution = proprietaire.createStatement()) {
            execution.execute("create role ancien_compte login createrole");
            execution.execute("create table ancienne (a int)");
            execution.execute("alter table ancienne owner to ancien_compte");
            try {
                ExecResult resultat = CompteDExecutionDEssai.jouer(base(), "ancien_compte", "secret-ancien");
                assertThat(resultat.getExitCode()).isNotZero();
                assertThat(resultat.getStderr()).contains("possède déjà des objets");
                try (var attribut = execution.executeQuery(
                        "select rolcreaterole from pg_roles where rolname = 'ancien_compte'")) {
                    attribut.next();
                    assertThat(attribut.getBoolean(1)).as("transaction annulée").isTrue();
                }
            } finally {
                execution.execute("drop table ancienne");
                execution.execute("drop role ancien_compte");
            }
        }
    }
}
