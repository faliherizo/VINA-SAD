package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import ca.vinaitsolution.telesoin.ApplicationTelesoin;
import ca.vinaitsolution.telesoin.application.plateforme.VerifierLEnvironnementDeLaBase;
import ca.vinaitsolution.telesoin.domain.plateforme.BaseDeProductionHorsDeLaProduction;
import ca.vinaitsolution.telesoin.domain.plateforme.BaseHorsProductionEnProduction;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotEmpreinteDEnvironnement;
import ca.vinaitsolution.telesoin.domain.plateforme.EmpreinteDisparue;
import ca.vinaitsolution.telesoin.domain.plateforme.NatureDEnvironnement;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * Devis 16.12 (ADR-0086), sur la vraie base : une instance de test refuse de démarrer sur une base de production —
 * une sauvegarde restaurée hors de la production —, et démarre normalement sur une base de sa nature ou sur celle
 * que la procédure d'anonymisation a ré-estampillée.
 *
 * <p>La base essayée est la sienne, créée sur le serveur PostgreSQL commun : la marquer production ne doit pas
 * empêcher les autres essais, qui partagent la base {@code telesoin}, de démarrer. L'application y est démarrée
 * entière, migrations comprises, comme en exploitation.
 */
@DisplayName("Empreinte d'environnement de la base sur PostgreSQL (Devis 16.12)")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class EmpreinteDEnvironnementSurPostgresTest extends SurPostgresReel {

    /** Le ré-estampillage tel que la procédure l'écrit (05_gouvernance/19, étape 5). */
    private static final String RE_ESTAMPILLAGE = "update empreinte_d_environnement set nature = 'TEST', "
            + "identifiant = gen_random_uuid(), estampillee_le = now() at time zone 'utc', "
            + "origine = 'Anonymisation de la copie du 2027-03-01, PV-2027-03, par resp.exploitation'";

    private static String base;

    /**
     * L'instance de test démarrée sur la copie ré-estampillée (essai 3), gardée ouverte pour les essais suivants : son
     * dépôt de l'empreinte juge la base telle que ces essais la laissent, sans redémarrer.
     */
    private static ConfigurableApplicationContext instanceDeTest;

    @Autowired private JdbcTemplate jdbc;
    @Autowired private Environment environnement;

    @BeforeEach
    void creerLaBase() {
        if (base == null) {
            base = "empreinte_" + UUID.randomUUID().toString().substring(0, 8);
            jdbc.execute("create database " + base);
        }
    }

    private String adresse() {
        return environnement.getProperty("spring.datasource.url").replaceFirst("/telesoin(\\?|$)", "/" + base + "$1");
    }

    private ConfigurableApplicationContext demarrer(String nature) {
        return new SpringApplicationBuilder(ApplicationTelesoin.class)
                .profiles("test-postgres")
                .run("--spring.datasource.url=" + adresse(),
                        "--spring.datasource.username=" + environnement.getProperty("spring.datasource.username"),
                        "--spring.datasource.password=" + environnement.getProperty("spring.datasource.password"),
                        "--spring.datasource.driver-class-name=org.postgresql.Driver",
                        "--spring.datasource.hikari.maximum-pool-size=2",
                        "--telesoin.environnement.nature=" + nature,
                        "--server.port=0");
    }

    private JdbcClient laBase() {
        return JdbcClient.create(new DriverManagerDataSource(adresse(),
                environnement.getProperty("spring.datasource.username"),
                environnement.getProperty("spring.datasource.password")));
    }

    private VerifierLEnvironnementDeLaBase verifier() {
        if (instanceDeTest == null) {
            instanceDeTest = demarrer("test");
        }
        return new VerifierLEnvironnementDeLaBase(instanceDeTest.getBean(DepotEmpreinteDEnvironnement.class),
                Clock.systemUTC(), UUID::randomUUID);
    }

    @AfterAll
    static void arreterLInstanceDeTest() {
        if (instanceDeTest != null) {
            instanceDeTest.close();
        }
    }

    private Map<String, Object> empreinte() {
        return laBase().sql("select nature, identifiant, origine from empreinte_d_environnement").query().singleRow();
    }

    private static List<Throwable> causes(Throwable refus) {
        List<Throwable> chaine = new ArrayList<>();
        for (Throwable cause = refus; cause != null; cause = cause.getCause()) {
            chaine.add(cause);
        }
        return chaine;
    }

    @Test
    @Order(1)
    @DisplayName("une base neuve, sous une instance de production, est estampillée production et démarre")
    void productionNeuve() {
        try (ConfigurableApplicationContext production = demarrer("production")) {
            assertThat(production.isActive()).isTrue();
        }

        assertThat(empreinte()).containsEntry("nature", "PRODUCTION").containsEntry("origine", "premier démarrage");
    }

    @Test
    @Order(2)
    @DisplayName("une instance de test refuse de démarrer sur la base de production restaurée, et dit quoi faire")
    void testSurProductionRefusee() {
        Object identifiant = empreinte().get("identifiant");

        Throwable refus = catchThrowable(() -> demarrer("recette").close());

        assertThat(causes(refus)).filteredOn(BaseDeProductionHorsDeLaProduction.class::isInstance).singleElement()
                .satisfies(cause -> assertThat(cause.getMessage()).contains("« test »", identifiant.toString(),
                        "anonymiser", "19_environnements_de_test_et_de_formation.md"));
        assertThat(empreinte()).containsEntry("nature", "PRODUCTION").containsEntry("identifiant", identifiant);
    }

    @Test
    @Order(3)
    @DisplayName("anonymisée et ré-estampillée par la procédure, la copie démarre sous l'instance de test")
    void copieReestampilleeAdmise() {
        Object identifiantDeProduction = empreinte().get("identifiant");
        laBase().sql(RE_ESTAMPILLAGE).update();

        try (ConfigurableApplicationContext test = demarrer("test")) {
            assertThat(test.isActive()).isTrue();
        }

        assertThat(empreinte()).containsEntry("nature", "TEST").doesNotContainEntry("identifiant",
                identifiantDeProduction);
        assertThat(empreinte().get("origine").toString()).startsWith("Anonymisation");
    }

    @Test
    @Order(4)
    @DisplayName("une instance de production refuse la base de test")
    void productionSurTestRefusee() {
        assertThat(catchThrowable(() -> verifier().executer(NatureDEnvironnement.PRODUCTION)))
                .isInstanceOf(BaseHorsProductionEnProduction.class);
    }

    @Test
    @Order(5)
    @DisplayName("une base qui a perdu son empreinte est refusée, jamais ré-estampillée d'office")
    void empreinteEffacee() {
        laBase().sql("delete from empreinte_d_environnement").update();

        assertThat(catchThrowable(() -> verifier().executer(NatureDEnvironnement.TEST)))
                .isInstanceOf(EmpreinteDisparue.class);
    }

    @Test
    @Order(6)
    @DisplayName("une base en attente, telle que la migration la laisse, reçoit une seule empreinte : la première")
    void baseEnAttente() {
        laBase().sql("insert into empreinte_d_environnement (seule) values (true)").update();

        VerifierLEnvironnementDeLaBase.Verification premiere = verifier().executer(NatureDEnvironnement.FORMATION);
        VerifierLEnvironnementDeLaBase.Verification seconde = verifier().executer(NatureDEnvironnement.TEST);

        assertThat(premiere.estampillee()).isTrue();
        assertThat(premiere.empreinte().nature()).isEqualTo(NatureDEnvironnement.FORMATION);
        assertThat(seconde.estampillee()).isFalse();
        assertThat(seconde.empreinte()).isEqualTo(premiere.empreinte());
        assertThat(laBase().sql("select count(*) from empreinte_d_environnement").query(Long.class).single())
                .isEqualTo(1L);
    }
}
