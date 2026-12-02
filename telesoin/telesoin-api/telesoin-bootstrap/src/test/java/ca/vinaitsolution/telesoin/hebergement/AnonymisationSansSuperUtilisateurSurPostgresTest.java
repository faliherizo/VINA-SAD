package ca.vinaitsolution.telesoin.hebergement;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * La même anonymisation (Devis 16.12), sous un propriétaire du schéma qui n'est pas super-utilisateur, comme sur Azure
 * Flexible Server (ADR-0134) : {@code NOSUPERUSER CREATEDB CREATEROLE}, membre d'{@code azure_pg_admin} (modélisé sans
 * aucun rôle prédéfini). Les déclencheurs d'ajout seul ne se lèvent plus par {@code session_replication_role}, mais
 * table par table, et sont rétablis avant la validation.
 */
@EssaiDIntegration
@DisplayName("Anonymisation outillée d'une copie, sans super-utilisateur, comme sur Azure Flexible Server (ADR-0134)")
class AnonymisationSansSuperUtilisateurSurPostgresTest extends AnonymisationSurPostgresTest {

    @Override
    protected String proprietaire() {
        return "telesoin_admin";
    }

    @Override
    protected String motDePasse() {
        return "administrateur-d-essai";
    }

    @Override
    protected void preparerLeServeur(PostgreSQLContainer<?> serveur) throws SQLException {
        try (Connection plateforme = DriverManager.getConnection(serveur.getJdbcUrl(), serveur.getUsername(),
                serveur.getPassword()); Statement sql = plateforme.createStatement()) {
            sql.execute("create role azure_pg_admin nologin nosuperuser");
            sql.execute("create role telesoin_admin login nosuperuser inherit createdb createrole noreplication "
                    + "nobypassrls password 'administrateur-d-essai' in role azure_pg_admin");
            sql.execute("alter database copie owner to telesoin_admin");
        }
    }

    @Test
    @Order(5)
    @DisplayName("après l'anonymisation, aucun déclencheur n'est resté levé, et le propriétaire n'est pas super-utilisateur")
    void declencheursRetablis() throws SQLException {
        try (Connection proprietaire = DriverManager.getConnection(base().getJdbcUrl(), proprietaire(), motDePasse());
             Statement sql = proprietaire.createStatement();
             ResultSet etat = sql.executeQuery("select (select count(*) from pg_trigger where not tgisinternal "
                     + "and tgenabled = 'D') || '/' || (select rolsuper from pg_roles where rolname = current_user)")) {
            etat.next();
            assertThat(etat.getString(1)).isEqualTo("0/false");
        }
    }
}
