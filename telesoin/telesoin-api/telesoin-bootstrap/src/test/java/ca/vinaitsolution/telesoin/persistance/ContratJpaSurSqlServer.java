package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Les suites de contrat des dépôts JPA sur SQL Server réel (ADR-0229), dans la tranche « sqlserver » de la chaîne
 * (étiquette héritée de {@link SurSqlServerReel}).
 *
 * <p>L'application entière démarre sur le conteneur de {@link SurSqlServerReel}, sous le profil {@code sqlserver}, comme
 * {@code DemarrageSurSqlServerTest} : Hibernate en validation, compte d'exécution membre de
 * {@code telesoin_application}, soumis à la Security Policy (ADR-0223); migrations sous l'administrateur. Un seul
 * contexte Spring pour toutes les suites, que ce socle porte seul.
 */
@SpringBootTest(properties = "telesoin.cloisonnement.compte-d-execution-separe=true")
@ActiveProfiles({"test-postgres", "sqlserver"})
@ExtendWith(PrepareCommeLesMigrations.class)
public abstract class ContratJpaSurSqlServer extends SurSqlServerReel implements BaseDuContratJpa {

    @Autowired private CloisonnementDeLaBase cloisonnement;
    @Autowired private EntityManager entites;
    @Autowired private TransactionTemplate transactions;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private DialecteSql dialecte;
    @Autowired private DepotEtablissements etablissements;

    @DynamicPropertySource
    static void configurerLaSource(DynamicPropertyRegistry registre) {
        registre.add("spring.datasource.url", () -> {
            sourceApplicative();
            return adresseJdbc();
        });
        registre.add("spring.datasource.username", () -> COMPTE_APPLICATIF);
        registre.add("spring.datasource.password", () -> MOT_DE_PASSE_APPLICATIF);
        registre.add("spring.datasource.hikari.maximum-pool-size", () -> "4");
        registre.add("spring.datasource.hikari.minimum-idle", () -> "0");
        registre.add("spring.liquibase.url", SurSqlServerReel::adresseJdbc);
        registre.add("spring.liquibase.user", SurSqlServerReel::compteAdministrateur);
        registre.add("spring.liquibase.password", SurSqlServerReel::motDePasseAdministrateur);
    }

    @Override
    public CloisonnementDeLaBase cloisonnement() {
        return cloisonnement;
    }

    @Override
    public EntityManager entites() {
        return entites;
    }

    @Override
    public TransactionTemplate transactions() {
        return transactions;
    }

    @Override
    public JdbcTemplate jdbcDeLApplication() {
        return jdbc;
    }

    @Override
    public DialecteSql dialecte() {
        return dialecte;
    }

    @Override
    public IdentifiantEtablissement etablissementNeuf() {
        IdentifiantEtablissement code = new IdentifiantEtablissement("S-" + UUID.randomUUID().toString().substring(0, 8));
        etablissements.enregistrer(Etablissement.inscrire(code, "Établissement d'essai " + code, "essai.contrat",
                Instant.now()));
        return code;
    }
}
