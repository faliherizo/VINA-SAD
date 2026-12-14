package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Les suites de contrat des dépôts JPA sur Oracle Database 23ai réel (US-609-i-1, ADR-0260), dans le groupe
 * {@code oracle} (marque et condition héritées de {@link SurOracleReel}).
 *
 * <p>L'application entière démarre sur le conteneur de {@link SurOracleReel}, sous le profil {@code oracle}, comme
 * {@link DemarrageSurOracleTest} : Hibernate en validation, un seul compte (le propriétaire du schéma) et un
 * cloisonnement substitué ({@link ApplicationSurOracle}) jusqu'à la VPD du sous-lot i-2. Les suites éprouvent donc le
 * mappage et les requêtes des dépôts, non l'isolation entre établissements : le socle
 * {@code leCloisonnementTientSousJpa} est suspendu ici. Un seul contexte Spring pour toutes. Seules les suites
 * entièrement vertes sur Oracle ont leur classe; la mesure des autres est dans l'inventaire 21 (§ 3).
 */
@SpringBootTest
@ActiveProfiles({"test-postgres", "oracle"})
@ExtendWith(PrepareCommeLesMigrations.class)
public abstract class ContratJpaSurOracle extends SurOracleReel implements BaseDuContratJpa {

    @TestBean(name = "cloisonnementDeLaBase",
            methodName = "ca.vinaitsolution.telesoin.persistance.ApplicationSurOracle#cloisonnementSansVpd")
    private CloisonnementDeLaBase cloisonnement;

    @Autowired private EntityManager entites;
    @Autowired private TransactionTemplate transactions;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private DialecteSql dialecte;
    @Autowired private DepotEtablissements etablissements;

    @DynamicPropertySource
    static void configurerLaSource(DynamicPropertyRegistry registre) {
        brancherLApplication(registre);
    }

    /**
     * Sans VPD, aucune base ne retient un établissement de lire les lignes d'un autre : ce socle des suites est
     * suspendu jusqu'au sous-lot i-2, qui le réactive en retirant cette redéfinition (inventaire 21, ADR-0260).
     */
    @Test
    @Disabled("Cloisonnement par VPD : sous-lot US-609-i-2 (ADR-0260)")
    @Override
    public void leCloisonnementTientSousJpa() {
        BaseDuContratJpa.super.leCloisonnementTientSousJpa();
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
        IdentifiantEtablissement code = new IdentifiantEtablissement("O-" + UUID.randomUUID().toString().substring(0, 8));
        etablissements.enregistrer(Etablissement.inscrire(code, "Établissement d'essai " + code, "essai.contrat",
                Instant.now()));
        return code;
    }
}
