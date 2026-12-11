package ca.vinaitsolution.telesoin.infrastructure.cloisonnement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Source de données cloisonnée (critère 13.9, ADR-0090)")
class SourceDeDonneesCloisonneeTest {

    private final CloisonnementDeLaBase cloisonnement = new CloisonnementDeLaBase(new ContexteSessionPostgres("telesoin_application"));

    private static Connection connexion(String produit, PreparedStatement instruction) throws SQLException {
        Connection connexion = mock(Connection.class);
        DatabaseMetaData metadonnees = mock(DatabaseMetaData.class);
        when(connexion.getMetaData()).thenReturn(metadonnees);
        when(metadonnees.getDatabaseProductName()).thenReturn(produit);
        when(connexion.prepareStatement(anyString())).thenReturn(instruction);
        return connexion;
    }

    @Test
    @DisplayName("chaque emprunt d'une connexion PostgreSQL reçoit la portée du fil")
    void postgres() throws SQLException {
        PreparedStatement instruction = mock(PreparedStatement.class);
        Connection connexion = connexion("PostgreSQL", instruction);
        DataSource cible = mock(DataSource.class);
        when(cible.getConnection()).thenReturn(connexion);
        when(cible.getConnection("u", "m")).thenReturn(connexion);
        SourceDeDonneesCloisonnee source = new SourceDeDonneesCloisonnee(cible, cloisonnement);

        assertThat(source.getConnection()).isSameAs(connexion);
        assertThat(source.getConnection("u", "m")).isSameAs(connexion);

        verify(instruction, org.mockito.Mockito.times(2)).execute();
    }

    @Test
    @DisplayName("sur une autre base, la connexion est rendue telle quelle")
    void autreBase() throws SQLException {
        PreparedStatement instruction = mock(PreparedStatement.class);
        Connection connexion = connexion("H2", instruction);
        DataSource cible = mock(DataSource.class);
        when(cible.getConnection()).thenReturn(connexion);

        assertThat(new SourceDeDonneesCloisonnee(cible, cloisonnement).getConnection()).isSameAs(connexion);
        verify(connexion, never()).prepareStatement(anyString());
    }

    @Test
    @DisplayName("une portée qui ne peut être posée ferme la connexion et fait échouer l'emprunt")
    void echec() throws SQLException {
        PreparedStatement instruction = mock(PreparedStatement.class);
        when(instruction.execute()).thenThrow(new SQLException("rôle inexistant"));
        Connection connexion = connexion("PostgreSQL", instruction);
        DataSource cible = mock(DataSource.class);
        when(cible.getConnection()).thenReturn(connexion);

        assertThatThrownBy(() -> new SourceDeDonneesCloisonnee(cible, cloisonnement).getConnection())
                .isInstanceOf(SQLException.class).hasMessageContaining("rôle inexistant");
        verify(connexion).close();
    }

    @Test
    @DisplayName("les variables de chaque portée")
    void portees() {
        PorteeDeLaBase migration = new PorteeDeLaBase.HorsCloisonnement(MotifDeContournement.MIGRATION);
        PorteeDeLaBase ordonnanceur = new PorteeDeLaBase.HorsCloisonnement(MotifDeContournement.ORDONNANCEUR);

        assertThat(migration.droitsDuProprietaire()).isTrue();
        assertThat(ordonnanceur.droitsDuProprietaire()).isFalse();
        assertThat(ordonnanceur.etablissement()).isEmpty();
        assertThat(new PorteeDeLaBase.Aucune().droitsDuProprietaire()).isFalse();
        assertThat(new PorteeDeLaBase.UnEtablissement(
                new ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement("x")).contournement()).isEmpty();
        assertThatThrownBy(() -> new PorteeDeLaBase.UnEtablissement(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new PorteeDeLaBase.HorsCloisonnement(null))
                .isInstanceOf(NullPointerException.class);
        assertThat(java.util.Arrays.stream(MotifDeContournement.values()).map(MotifDeContournement::valeur))
                .containsExactly("migration", "amorcage", "authentification", "fin-de-contrat", "exploitation",
                        "ordonnanceur", "appareil-inconnu", "verification-d-unicite", "fournisseur-de-signature");
    }
}
