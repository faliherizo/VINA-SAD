package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import jakarta.persistence.EntityManager;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Les suites de contrat des dépôts JPA sur PostgreSQL réel (ADR-0229) : l'application de {@link SurPostgresReel},
 * sous le rôle {@code telesoin_application} et la sécurité au niveau des lignes (ADR-0090).
 */
public abstract class ContratJpaSurPostgres extends SurPostgresReel implements BaseDuContratJpa {

    @Autowired private CloisonnementDeLaBase cloisonnement;
    @Autowired private EntityManager entites;
    @Autowired private TransactionTemplate transactions;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private DialecteSql dialecte;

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
        return nouvelEtablissement();
    }
}
