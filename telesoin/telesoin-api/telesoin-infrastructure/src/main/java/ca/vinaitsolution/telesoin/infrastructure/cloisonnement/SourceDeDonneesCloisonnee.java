package ca.vinaitsolution.telesoin.infrastructure.cloisonnement;

import java.sql.Connection;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.springframework.jdbc.datasource.DelegatingDataSource;

/**
 * Source de données de l'application : chaque connexion empruntée reçoit la portée du fil courant (critère 13.9,
 * ADR-0090).
 *
 * <p>La portée est posée à chaque emprunt, et non seulement à l'ouverture de la connexion physique : une connexion
 * rendue au pool par un traitement ne transmet rien au suivant. Sur une autre base que celle du SGBD configuré (base
 * en mémoire du développement), rien n'est posé : la sécurité au niveau des lignes n'y existe pas.
 */
public class SourceDeDonneesCloisonnee extends DelegatingDataSource {

    private final CloisonnementDeLaBase cloisonnement;
    private volatile Boolean cloisonnable;

    public SourceDeDonneesCloisonnee(DataSource cible, CloisonnementDeLaBase cloisonnement) {
        super(cible);
        this.cloisonnement = cloisonnement;
        cloisonnement.surveiller(this);
    }

    @Override
    public Connection getConnection() throws SQLException {
        return cloisonnee(super.getConnection());
    }

    @Override
    public Connection getConnection(String utilisateur, String motDePasse) throws SQLException {
        return cloisonnee(super.getConnection(utilisateur, motDePasse));
    }

    private Connection cloisonnee(Connection connexion) throws SQLException {
        if (cloisonnable == null) {
            cloisonnable = cloisonnement.sAppliqueA(connexion);
        }
        if (Boolean.TRUE.equals(cloisonnable)) {
            try {
                cloisonnement.appliquer(connexion);
            } catch (SQLException | RuntimeException echec) {
                connexion.close();
                throw echec;
            }
        }
        return connexion;
    }
}
