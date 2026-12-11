package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.PorteeDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.SourceDeDonneesCloisonnee;
import java.sql.Connection;
import java.sql.SQLException;
import javax.sql.DataSource;
import liquibase.integration.spring.SpringLiquibase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.StaticListableBeanFactory;

@DisplayName("Configuration du cloisonnement de la base (critère 13.9, ADR-0090)")
class ConfigurationDuCloisonnementTest {

    private final CloisonnementDeLaBase cloisonnement = new CloisonnementDeLaBase(new ca.vinaitsolution.telesoin.infrastructure.cloisonnement.ContexteSessionPostgres("telesoin_application"));
    private final ConfigurationDuCloisonnement.EnveloppeDeLaSourceDeDonnees enveloppe = enveloppe();

    private ConfigurationDuCloisonnement.EnveloppeDeLaSourceDeDonnees enveloppe() {
        StaticListableBeanFactory fabrique = new StaticListableBeanFactory();
        fabrique.addBean("cloisonnementDeLaBase", cloisonnement);
        return new ConfigurationDuCloisonnement.EnveloppeDeLaSourceDeDonnees(
                fabrique.getBeanProvider(CloisonnementDeLaBase.class));
    }

    @Test
    @DisplayName("la source de données est enveloppée une fois; les autres composants passent tels quels")
    void enveloppeUneFois() {
        DataSource source = mock(DataSource.class);
        Object enveloppee = this.enveloppe.postProcessAfterInitialization(source, "dataSource");

        assertThat(enveloppee).isInstanceOf(SourceDeDonneesCloisonnee.class);
        assertThat(this.enveloppe.postProcessAfterInitialization(enveloppee, "dataSource")).isSameAs(enveloppee);
        assertThat(this.enveloppe.postProcessAfterInitialization("autre", "autre")).isEqualTo("autre");
        assertThat(this.enveloppe.postProcessBeforeInitialization("autre", "autre")).isEqualTo("autre");
    }

    @Test
    @DisplayName("les migrations empruntent leurs connexions sous le contournement « migration », une seule fois")
    void migrations() throws SQLException {
        DataSource cible = mock(DataSource.class);
        Connection connexion = mock(Connection.class);
        PorteeDeLaBase[] porteeALEmprunt = new PorteeDeLaBase[1];
        when(cible.getConnection()).thenAnswer(appel -> {
            porteeALEmprunt[0] = cloisonnement.courante();
            return connexion;
        });
        SpringLiquibase migrations = new SpringLiquibase();
        migrations.setDataSource(cible);

        this.enveloppe.postProcessBeforeInitialization(migrations, "liquibase");
        DataSource source = migrations.getDataSource();
        this.enveloppe.postProcessBeforeInitialization(migrations, "liquibase");

        assertThat(migrations.getDataSource()).isSameAs(source);
        assertThat(source.getConnection()).isSameAs(connexion);
        assertThat(porteeALEmprunt[0])
                .isEqualTo(new PorteeDeLaBase.HorsCloisonnement(MotifDeContournement.MIGRATION));
        assertThat(cloisonnement.courante()).isEqualTo(new PorteeDeLaBase.Aucune());
        assertThat(this.enveloppe.postProcessBeforeInitialization(new SpringLiquibase(), "vide")).isNotNull();
    }

    @Test
    @DisplayName("l'échec d'un emprunt des migrations est rendu tel quel")
    void echecDesMigrations() throws SQLException {
        DataSource cible = mock(DataSource.class);
        when(cible.getConnection()).thenThrow(new SQLException("base injoignable"));
        DataSource source = new ConfigurationDuCloisonnement.SourceDesMigrations(cible, cloisonnement);

        assertThatThrownBy(source::getConnection).isInstanceOf(SQLException.class).hasMessage("base injoignable");
    }

    @Test
    @DisplayName("la garde laisse passer une autre base que PostgreSQL")
    void gardeHorsPostgres() throws Exception {
        DataSource source = mock(DataSource.class);
        Connection connexion = mock(Connection.class);
        java.sql.DatabaseMetaData metadonnees = mock(java.sql.DatabaseMetaData.class);
        when(source.getConnection()).thenReturn(connexion);
        when(connexion.getMetaData()).thenReturn(metadonnees);
        when(metadonnees.getDatabaseProductName()).thenReturn("H2");

        new GardeDuCloisonnement(source).run(null);

        assertThat(new GardeDuCloisonnement(source).getOrder()).isEqualTo(Integer.MIN_VALUE);
    }
}
