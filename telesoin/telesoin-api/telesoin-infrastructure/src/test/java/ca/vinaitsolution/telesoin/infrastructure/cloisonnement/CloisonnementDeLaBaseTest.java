package ca.vinaitsolution.telesoin.infrastructure.cloisonnement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.infrastructure.securite.UtilisateurTelesoin;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Set;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.ConnectionHolder;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@DisplayName("Portée de la base du fil courant (critère 13.9, ADR-0090)")
class CloisonnementDeLaBaseTest {

    private static final IdentifiantEtablissement A = new IdentifiantEtablissement("ESSAI-A");
    private static final IdentifiantEtablissement B = new IdentifiantEtablissement("ESSAI-B");

    private final CloisonnementDeLaBase cloisonnement = new CloisonnementDeLaBase(new ContexteSessionPostgres("telesoin_application"));

    @AfterEach
    void nettoyer() {
        SecurityContextHolder.clearContext();
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.setActualTransactionActive(false);
        }
        java.util.List.copyOf(TransactionSynchronizationManager.getResourceMap().keySet())
                .forEach(TransactionSynchronizationManager::unbindResource);
    }

    private static void authentifier(Object principal, boolean authentifie) {
        var jeton = authentifie
                ? UsernamePasswordAuthenticationToken.authenticated(principal, null, java.util.List.of())
                : UsernamePasswordAuthenticationToken.unauthenticated(principal, null);
        SecurityContextHolder.getContext().setAuthentication(jeton);
    }

    private static Connection connexion(String produit, PreparedStatement instruction) throws SQLException {
        Connection connexion = mock(Connection.class);
        DatabaseMetaData metadonnees = mock(DatabaseMetaData.class);
        when(connexion.getMetaData()).thenReturn(metadonnees);
        when(metadonnees.getDatabaseProductName()).thenReturn(produit);
        when(connexion.prepareStatement(anyString())).thenReturn(instruction);
        return connexion;
    }

    @Test
    @DisplayName("sans portée ni identité, rien")
    void aucune() {
        assertThat(cloisonnement.courante()).isEqualTo(new PorteeDeLaBase.Aucune());
        authentifier(new UtilisateurTelesoin("x", A, Set.of(Role.ROLE_TS_INTERVENANT)), false);
        assertThat(cloisonnement.courante()).isEqualTo(new PorteeDeLaBase.Aucune());
        authentifier("anonyme", true);
        assertThat(cloisonnement.courante()).isEqualTo(new PorteeDeLaBase.Aucune());
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken(null, null));
        assertThat(cloisonnement.courante()).isEqualTo(new PorteeDeLaBase.Aucune());
    }

    @Test
    @DisplayName("l'identité authentifiée donne son établissement, ou l'exploitation à la super-administration")
    void identite() {
        authentifier(new UtilisateurTelesoin("inf", A, Set.of(Role.ROLE_TS_INTERVENANT)), true);
        assertThat(cloisonnement.courante()).isEqualTo(new PorteeDeLaBase.UnEtablissement(A));

        authentifier(new UtilisateurTelesoin("exp", B, Set.of(Role.ROLE_TS_SUPER_ADMIN)), true);
        assertThat(cloisonnement.courante())
                .isEqualTo(new PorteeDeLaBase.HorsCloisonnement(MotifDeContournement.EXPLOITATION));
    }

    @Test
    @DisplayName("lire l'identité depuis la session en base n'appelle pas de nouveau la lecture de l'identité")
    void lectureImbriqueeDeLIdentite() {
        PorteeDeLaBase[] pendantLaLecture = new PorteeDeLaBase[1];
        SecurityContextHolder.getContextHolderStrategy().setDeferredContext(() -> {
            pendantLaLecture[0] = cloisonnement.courante();
            var contexte = SecurityContextHolder.createEmptyContext();
            contexte.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                    new UtilisateurTelesoin("inf", A, Set.of(Role.ROLE_TS_INTERVENANT)), null, java.util.List.of()));
            return contexte;
        });

        assertThat(cloisonnement.courante()).isEqualTo(new PorteeDeLaBase.UnEtablissement(A));
        assertThat(pendantLaLecture[0]).isEqualTo(new PorteeDeLaBase.Aucune());
    }

    @Test
    @DisplayName("l'identité l'emporte sur un contournement, mais pas sur une restriction")
    void preseance() {
        authentifier(new UtilisateurTelesoin("inf", A, Set.of(Role.ROLE_TS_INTERVENANT)), true);

        assertThat(cloisonnement.contourner(MotifDeContournement.AUTHENTIFICATION, cloisonnement::courante))
                .isEqualTo(new PorteeDeLaBase.UnEtablissement(A));
        SecurityContextHolder.clearContext();
        assertThat(cloisonnement.contourner(MotifDeContournement.ORDONNANCEUR, () ->
                cloisonnement.restreindreA(B, () -> {
                    authentifier(new UtilisateurTelesoin("inf", A, Set.of(Role.ROLE_TS_INTERVENANT)), true);
                    return cloisonnement.courante();
                }))).isEqualTo(new PorteeDeLaBase.UnEtablissement(B));
    }

    @Test
    @DisplayName("l'appareil inconnu et la vérification d'unicité l'emportent sur l'identité, et eux seuls")
    void appareilInconnu() {
        authentifier(new UtilisateurTelesoin("passerelle", A, Set.of()), true);

        assertThat(cloisonnement.contourner(MotifDeContournement.APPAREIL_INCONNU, cloisonnement::courante))
                .isEqualTo(new PorteeDeLaBase.HorsCloisonnement(MotifDeContournement.APPAREIL_INCONNU));
        assertThat(cloisonnement.courante()).isEqualTo(new PorteeDeLaBase.UnEtablissement(A));
        assertThat(java.util.Arrays.stream(MotifDeContournement.values())
                .filter(MotifDeContournement::prevautSurLIdentite))
                .containsExactly(MotifDeContournement.APPAREIL_INCONNU, MotifDeContournement.VERIFICATION_D_UNICITE);
        assertThat(cloisonnement.contourner(MotifDeContournement.VERIFICATION_D_UNICITE, cloisonnement::courante))
                .isEqualTo(new PorteeDeLaBase.HorsCloisonnement(MotifDeContournement.VERIFICATION_D_UNICITE));
    }

    @Test
    @DisplayName("une portée posée se lève à la sortie, en rendant la précédente")
    void imbrication() {
        PorteeDeLaBase interieure = cloisonnement.contourner(MotifDeContournement.ORDONNANCEUR, () -> {
            PorteeDeLaBase restreinte = cloisonnement.restreindreA(A, cloisonnement::courante);
            assertThat(cloisonnement.courante())
                    .isEqualTo(new PorteeDeLaBase.HorsCloisonnement(MotifDeContournement.ORDONNANCEUR));
            return restreinte;
        });

        assertThat(interieure).isEqualTo(new PorteeDeLaBase.UnEtablissement(A));
        assertThat(cloisonnement.courante()).isEqualTo(new PorteeDeLaBase.Aucune());
        assertThat(cloisonnement.restreindreA(A, () -> cloisonnement.restreindreA(B, cloisonnement::courante)))
                .isEqualTo(new PorteeDeLaBase.UnEtablissement(A));
    }

    @Test
    @DisplayName("la portée devient trois variables de session : rôle, établissement, contournement")
    void appliquer() throws SQLException {
        PreparedStatement instruction = mock(PreparedStatement.class);
        Connection connexion = connexion("PostgreSQL", instruction);

        cloisonnement.restreindreA(A, () -> appliquerSansErreur(connexion));
        verify(instruction).setString(1, "telesoin_application");
        verify(instruction).setString(2, "ESSAI-A");
        verify(instruction).setString(3, "");

        cloisonnement.contourner(MotifDeContournement.MIGRATION, () -> appliquerSansErreur(connexion));
        verify(instruction).setString(1, "none");
        verify(instruction).setString(3, "migration");
    }

    @Test
    @DisplayName("sans rôle applicatif configuré, la connexion garde son rôle de connexion")
    void sansRoleApplicatif() throws SQLException {
        PreparedStatement instruction = mock(PreparedStatement.class);

        new CloisonnementDeLaBase(new ContexteSessionPostgres(" ")).appliquer(connexion("PostgreSQL", instruction));
        new CloisonnementDeLaBase(new ContexteSessionPostgres(null)).appliquer(connexion("PostgreSQL", instruction));

        verify(instruction, org.mockito.Mockito.times(2)).setString(1, "none");
    }

    @Test
    @DisplayName("une portée changée pendant une transaction est reportée sur sa connexion, puis rétablie")
    void transactionEnCours() throws SQLException {
        DataSource source = mock(DataSource.class);
        cloisonnement.surveiller(source);
        PreparedStatement instruction = mock(PreparedStatement.class);
        Connection connexion = connexion("PostgreSQL", instruction);
        TransactionSynchronizationManager.setActualTransactionActive(true);
        TransactionSynchronizationManager.bindResource(source, new ConnectionHolder(connexion));

        cloisonnement.restreindreA(A, () -> null);

        verify(instruction).setString(2, "ESSAI-A");
        verify(instruction).setString(2, "");
    }

    @Test
    @DisplayName("hors transaction, sur une autre base, ou sur une transaction en échec, rien n'est reporté")
    void transactionSansReport() throws SQLException {
        DataSource source = mock(DataSource.class);
        PreparedStatement instruction = mock(PreparedStatement.class);
        Connection h2 = connexion("H2", instruction);

        cloisonnement.restreindreA(A, () -> null);
        cloisonnement.surveiller(source);
        cloisonnement.restreindreA(A, () -> null);
        TransactionSynchronizationManager.setActualTransactionActive(true);
        cloisonnement.restreindreA(A, () -> null);
        TransactionSynchronizationManager.bindResource(source, new ConnectionHolder(h2));
        cloisonnement.restreindreA(A, () -> null);
        verify(h2, never()).prepareStatement(anyString());

        TransactionSynchronizationManager.unbindResource(source);
        Connection enEchec = connexion("PostgreSQL", instruction);
        when(instruction.execute()).thenThrow(new SQLException("transaction annulée"));
        TransactionSynchronizationManager.bindResource(source, new ConnectionHolder(enEchec));
        assertThat(cloisonnement.restreindreA(A, () -> "fait")).isEqualTo("fait");
    }

    @Test
    @DisplayName("un détenteur de connexion vide n'est pas sollicité")
    void detenteurVide() {
        DataSource source = mock(DataSource.class);
        cloisonnement.surveiller(source);
        TransactionSynchronizationManager.setActualTransactionActive(true);
        ConnectionHolder vide = new ConnectionHolder(mock(Connection.class)) {
            {
                setConnection(null);
            }
        };
        TransactionSynchronizationManager.bindResource(source, vide);

        assertThat(cloisonnement.restreindreA(A, () -> "fait")).isEqualTo("fait");
    }

    private Void appliquerSansErreur(Connection connexion) {
        try {
            cloisonnement.appliquer(connexion);
            return null;
        } catch (SQLException echec) {
            throw new IllegalStateException(echec);
        }
    }
}
