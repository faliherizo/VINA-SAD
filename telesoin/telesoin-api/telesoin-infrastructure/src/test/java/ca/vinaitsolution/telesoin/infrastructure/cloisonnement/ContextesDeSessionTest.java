package ca.vinaitsolution.telesoin.infrastructure.cloisonnement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.Sgbd;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.SgbdNonPrisEnCharge;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contextes de session par SGBD et leur catalogue (ADR-0223). Ce qu'ils posent réellement est vérifié sur chaque SGBD
 * par le contrat d'isolation; ici, la liaison des valeurs et le choix par la configuration.
 */
@DisplayName("Contextes de session par SGBD (ADR-0223)")
class ContextesDeSessionTest {

    private static final IdentifiantEtablissement A = new IdentifiantEtablissement("ESSAI-A");

    private static Connection connexion(String produit, PreparedStatement instruction) throws SQLException {
        Connection connexion = mock(Connection.class);
        DatabaseMetaData metadonnees = mock(DatabaseMetaData.class);
        when(connexion.getMetaData()).thenReturn(metadonnees);
        when(metadonnees.getDatabaseProductName()).thenReturn(produit);
        when(connexion.prepareStatement(anyString())).thenReturn(instruction);
        return connexion;
    }

    @Test
    @DisplayName("SQL Server : l'établissement et le contournement vont dans SESSION_CONTEXT, sans rôle")
    void sqlServerUnEtablissement() throws SQLException {
        PreparedStatement instruction = mock(PreparedStatement.class);
        Connection connexion = connexion("Microsoft SQL Server", instruction);

        new ContexteSessionSqlServer().ouvrir(connexion, new PorteeDeLaBase.UnEtablissement(A));

        verify(connexion).prepareStatement(contains("sp_set_session_context @key = N'telesoin.etablissement'"));
        verify(instruction).setString(1, "ESSAI-A");
        verify(instruction).setNull(2, Types.NVARCHAR);
        verify(instruction).execute();
    }

    @Test
    @DisplayName("SQL Server : sans portée, les deux clés sont effacées; un contournement est posé par son nom")
    void sqlServerAucuneEtContournement() throws SQLException {
        PreparedStatement aucune = mock(PreparedStatement.class);
        new ContexteSessionSqlServer().ouvrir(connexion("Microsoft SQL Server", aucune), new PorteeDeLaBase.Aucune());
        verify(aucune).setNull(1, Types.NVARCHAR);
        verify(aucune).setNull(2, Types.NVARCHAR);
        verify(aucune, never()).setString(org.mockito.ArgumentMatchers.anyInt(), anyString());

        PreparedStatement migration = mock(PreparedStatement.class);
        new ContexteSessionSqlServer().ouvrir(connexion("Microsoft SQL Server", migration),
                new PorteeDeLaBase.HorsCloisonnement(MotifDeContournement.MIGRATION));
        verify(migration).setNull(1, Types.NVARCHAR);
        verify(migration).setString(2, "migration");
    }

    @Test
    @DisplayName("chaque contexte nomme son SGBD")
    void sgbdDesContextes() {
        assertThat(new ContexteSessionSqlServer().sgbd()).isEqualTo(Sgbd.SQL_SERVER);
        assertThat(new ContexteSessionPostgres("telesoin_application").sgbd()).isEqualTo(Sgbd.POSTGRESQL);
    }

    @Test
    @DisplayName("le catalogue livré rend le contexte du SGBD configuré")
    void catalogueLivre() {
        CatalogueDesContextesDeSession catalogue = CatalogueDesContextesDeSession.livres("telesoin_application");

        assertThat(catalogue.pour(Sgbd.POSTGRESQL)).isInstanceOf(ContexteSessionPostgres.class);
        assertThat(catalogue.pour(Sgbd.SQL_SERVER)).isInstanceOf(ContexteSessionSqlServer.class);
    }

    @Test
    @DisplayName("Oracle n'a pas de contexte tant que la VPD n'existe pas : l'API refuse de démarrer sur Oracle (ADR-0260)")
    void oracleSansContexte() {
        CatalogueDesContextesDeSession catalogue = CatalogueDesContextesDeSession.livres("telesoin_application");

        assertThatThrownBy(() -> catalogue.pour(Sgbd.ORACLE)).isInstanceOf(SgbdNonPrisEnCharge.class)
                .hasMessageContaining("oracle");
    }

    @Test
    @DisplayName("un SGBD sans contexte refuse le démarrage; deux contextes pour un même SGBD aussi")
    void catalogueIncomplet() {
        CatalogueDesContextesDeSession postgresSeul = new CatalogueDesContextesDeSession(
                List.of(new ContexteSessionPostgres("")));

        assertThatThrownBy(() -> postgresSeul.pour(Sgbd.SQL_SERVER)).isInstanceOf(SgbdNonPrisEnCharge.class)
                .hasMessageContaining("sqlserver");
        assertThatThrownBy(() -> new CatalogueDesContextesDeSession(
                List.of(new ContexteSessionSqlServer(), new ContexteSessionSqlServer())))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Microsoft SQL Server");
    }

    @Test
    @DisplayName("le cloisonnement exige un contexte de session")
    void contexteExige() {
        assertThatThrownBy(() -> new CloisonnementDeLaBase(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("sur SQL Server, la source cloisonnée pose la portée par SESSION_CONTEXT; PostgreSQL n'y est pas visé")
    void sourceSurSqlServer() throws SQLException {
        CloisonnementDeLaBase cloisonnement = new CloisonnementDeLaBase(new ContexteSessionSqlServer());
        PreparedStatement instruction = mock(PreparedStatement.class);
        Connection sqlServer = connexion("Microsoft SQL Server", instruction);
        DataSource cible = mock(DataSource.class);
        when(cible.getConnection()).thenReturn(sqlServer);

        cloisonnement.restreindreA(A, () -> {
            try {
                return new SourceDeDonneesCloisonnee(cible, cloisonnement).getConnection();
            } catch (SQLException echec) {
                throw new IllegalStateException(echec);
            }
        });

        verify(instruction).setString(1, "ESSAI-A");
        assertThat(cloisonnementSAppliqueA(cloisonnement, "PostgreSQL")).isFalse();
    }

    private static boolean cloisonnementSAppliqueA(CloisonnementDeLaBase cloisonnement, String produit)
            throws SQLException {
        return cloisonnement.sAppliqueA(connexion(produit, mock(PreparedStatement.class)));
    }
}
