package ca.vinaitsolution.telesoin.infrastructure.analytique;

import ca.vinaitsolution.telesoin.domain.analytique.AccesParCompteDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.MotDePasseDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.NomDeCompteDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.PageDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.RequeteAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.ResultatAnalytique;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;
import java.util.Properties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Lecture des vues analytiques <strong>sous le compte de lecture lui-même</strong> (critère 11.3, ADR-0098).
 *
 * <p>Chaque appel ouvre une connexion à la base avec les identifiants reçus, sans passer par le réservoir de
 * l'application : c'est la base qui vérifie le mot de passe (SCRAM sur PostgreSQL, utilisateur contenu sur SQL Server),
 * qui refuse un compte révoqué et qui cloisonne par les vues. Le flux ne peut donc rien lire qu'un outil de BI branché
 * directement sur la base avec le même compte ne lirait pas. Ce qui est un refus des identifiants, et non une panne,
 * c'est le dialecte du SGBD servi qui le reconnaît (US-609-f).
 */
@Component
public class AccesParCompteDeLectureJdbc implements AccesParCompteDeLecture {

    private final String adresse;
    private final DialecteSql dialecte;

    public AccesParCompteDeLectureJdbc(@Value("${spring.datasource.url}") String adresse, DialecteSql dialecte) {
        this.adresse = adresse;
        this.dialecte = dialecte;
    }

    /** La base est injoignable ou a refusé autre chose que les identifiants. */
    public static class LectureAnalytiqueIndisponible extends RuntimeException {
        public LectureAnalytiqueIndisponible(String message, Throwable cause) {
            super(message, cause);
        }
    }

    @Override
    public Optional<IdentifiantEtablissement> authentifier(NomDeCompteDeLecture nom, MotDePasseDeLecture motDePasse) {
        try (Connection connexion = connecter(nom, motDePasse);
             PreparedStatement instruction = connexion.prepareStatement("select analytique.etablissement_du_compte()");
             ResultSet resultat = instruction.executeQuery()) {
            resultat.next();
            return Optional.ofNullable(resultat.getString(1)).map(IdentifiantEtablissement::new);
        } catch (SQLException echec) {
            if (dialecte.refusDAuthentification(echec)) {
                return Optional.empty();
            }
            throw new LectureAnalytiqueIndisponible("Lecture analytique impossible (état SQL %s)."
                    .formatted(echec.getSQLState()), echec);
        }
    }

    @Override
    public ResultatAnalytique lire(NomDeCompteDeLecture nom, MotDePasseDeLecture motDePasse,
                                   RequeteAnalytique requete, PageDeLecture page) {
        try (Connection connexion = connecter(nom, motDePasse)) {
            return LignesAnalytiques.lire(connexion, requete, page, dialecte);
        } catch (SQLException echec) {
            throw new LectureAnalytiqueIndisponible("Lecture analytique impossible (état SQL %s)."
                    .formatted(echec.getSQLState()), echec);
        }
    }

    private Connection connecter(NomDeCompteDeLecture nom, MotDePasseDeLecture motDePasse) throws SQLException {
        Properties proprietes = new Properties();
        proprietes.setProperty("user", nom.valeur());
        proprietes.setProperty("password", motDePasse.valeur());
        proprietes.setProperty("ApplicationName", "telesoin-flux-analytique");
        proprietes.setProperty("connectTimeout", "10");
        Connection connexion = DriverManager.getConnection(adresse, proprietes);
        connexion.setReadOnly(true);
        return connexion;
    }
}
