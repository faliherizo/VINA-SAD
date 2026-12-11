package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.AspectDuCloisonnement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CatalogueDesContextesDeSession;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.SourceDeDonneesCloisonnee;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.Sgbd;
import java.sql.Connection;
import java.sql.SQLException;
import javax.sql.DataSource;
import liquibase.integration.spring.SpringLiquibase;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.datasource.DelegatingDataSource;

/**
 * Critère 13.9 (ADR-0090, ADR-0223) : sécurité au niveau des lignes, posée à chaque emprunt de connexion.
 *
 * <p>La source de données de l'application est enveloppée : chaque connexion reçoit la portée du fil courant, par le
 * contexte de session du SGBD que nomme {@code telesoin.persistance.sgbd} — sur PostgreSQL, elle endosse en plus le
 * rôle applicatif, non propriétaire des tables. Les migrations, elles, passent sous le contournement
 * {@link MotifDeContournement#MIGRATION}, avec les droits du propriétaire.
 */
@Configuration(proxyBeanMethods = false)
public class ConfigurationDuCloisonnement {

    @Bean
    public static CloisonnementDeLaBase cloisonnementDeLaBase(
            @Value("${telesoin.cloisonnement.role-applicatif:telesoin_application}") String roleApplicatif,
            @Value("${telesoin.persistance.sgbd:postgresql}") String sgbd) {
        return new CloisonnementDeLaBase(CatalogueDesContextesDeSession.livres(roleApplicatif)
                .pour(Sgbd.depuisLaConfiguration(sgbd)));
    }

    @Bean
    public static AspectDuCloisonnement aspectDuCloisonnement(CloisonnementDeLaBase cloisonnement) {
        return new AspectDuCloisonnement(cloisonnement);
    }

    @Bean
    public static BeanPostProcessor enveloppeDeLaSourceDeDonnees(ObjectProvider<CloisonnementDeLaBase> cloisonnement) {
        return new EnveloppeDeLaSourceDeDonnees(cloisonnement);
    }

    @Bean
    public GardeDuCloisonnement gardeDuCloisonnement(DataSource source) {
        return new GardeDuCloisonnement(source);
    }

    @Bean
    public GardeDuCompteDExecution gardeDuCompteDExecution(DataSource source,
            @Value("${telesoin.cloisonnement.compte-d-execution-separe:false}") boolean separationExigee) {
        return new GardeDuCompteDExecution(source, separationExigee);
    }

    /** Enveloppe la source de données de l'application, et donne aux migrations les droits du propriétaire. */
    static final class EnveloppeDeLaSourceDeDonnees implements BeanPostProcessor {

        private final ObjectProvider<CloisonnementDeLaBase> cloisonnement;

        EnveloppeDeLaSourceDeDonnees(ObjectProvider<CloisonnementDeLaBase> cloisonnement) {
            this.cloisonnement = cloisonnement;
        }

        @Override
        public Object postProcessBeforeInitialization(Object bean, String nom) {
            if (bean instanceof SpringLiquibase migrations && migrations.getDataSource() != null
                    && !(migrations.getDataSource() instanceof SourceDesMigrations)) {
                migrations.setDataSource(new SourceDesMigrations(migrations.getDataSource(), cloisonnement.getObject()));
            }
            return bean;
        }

        @Override
        public Object postProcessAfterInitialization(Object bean, String nom) {
            if (bean instanceof DataSource source && !(bean instanceof DelegatingDataSource)) {
                return new SourceDeDonneesCloisonnee(source, cloisonnement.getObject());
            }
            return bean;
        }
    }

    /** Connexions des migrations : contournement {@link MotifDeContournement#MIGRATION}, rôle du propriétaire. */
    static final class SourceDesMigrations extends DelegatingDataSource {

        private final CloisonnementDeLaBase cloisonnement;

        SourceDesMigrations(DataSource cible, CloisonnementDeLaBase cloisonnement) {
            super(cible);
            this.cloisonnement = cloisonnement;
        }

        @Override
        public Connection getConnection() throws SQLException {
            try {
                return cloisonnement.contourner(MotifDeContournement.MIGRATION, () -> {
                    try {
                        return super.getConnection();
                    } catch (SQLException echec) {
                        throw new EchecDeConnexion(echec);
                    }
                });
            } catch (EchecDeConnexion echec) {
                throw echec.getCause();
            }
        }
    }

    /** Porte une {@link SQLException} hors d'un {@code Supplier}. */
    static final class EchecDeConnexion extends RuntimeException {
        EchecDeConnexion(SQLException cause) {
            super(cause);
        }

        @Override
        public synchronized SQLException getCause() {
            return (SQLException) super.getCause();
        }
    }
}
