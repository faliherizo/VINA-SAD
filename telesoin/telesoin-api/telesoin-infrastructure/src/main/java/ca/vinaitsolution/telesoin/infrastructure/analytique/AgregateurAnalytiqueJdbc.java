package ca.vinaitsolution.telesoin.infrastructure.analytique;

import ca.vinaitsolution.telesoin.domain.analytique.AgregateurAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.Cellule;
import ca.vinaitsolution.telesoin.domain.analytique.NatureDeColonne;
import ca.vinaitsolution.telesoin.domain.analytique.PointDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.RequeteDeGraphique;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lecture agrégée des vues analytiques pour les graphiques des tableaux de bord (critère 11.3, ADR-0139).
 *
 * <p>Comme {@link LecteurAnalytiqueJdbc} : connexion de l'application, sous le rôle {@code telesoin_application} et
 * l'établissement de l'appelant (ADR-0090), que les vues filtrent elles-mêmes; transaction en lecture seule,
 * interrompue au-delà de {@link LignesAnalytiques#DELAI_EN_SECONDES} secondes.
 */
@Component
public class AgregateurAnalytiqueJdbc implements AgregateurAnalytique {

    private final JdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public AgregateurAnalytiqueJdbc(JdbcTemplate jdbc, DialecteSql dialecte) {
        this.jdbc = jdbc;
        this.dialecte = dialecte;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PointDeGraphique> agreger(IdentifiantEtablissement etablissement, RequeteDeGraphique requete) {
        return jdbc.execute((ConnectionCallback<List<PointDeGraphique>>) connexion -> lire(connexion, requete, dialecte));
    }

    static List<PointDeGraphique> lire(Connection connexion, RequeteDeGraphique requete, DialecteSql dialecte)
            throws SQLException {
        RequeteSqlDeGraphique sql = RequeteSqlDeGraphique.pour(requete, dialecte);
        List<PointDeGraphique> points = new ArrayList<>();
        try (PreparedStatement instruction = connexion.prepareStatement(sql.sql())) {
            instruction.setQueryTimeout(LignesAnalytiques.DELAI_EN_SECONDES);
            for (int rang = 0; rang < sql.parametres().size(); rang++) {
                instruction.setObject(rang + 1, sql.parametres().get(rang));
            }
            try (ResultSet resultat = instruction.executeQuery()) {
                while (resultat.next()) {
                    points.add(point(resultat, requete));
                }
            }
        }
        return points;
    }

    private static PointDeGraphique point(ResultSet resultat, RequeteDeGraphique requete) throws SQLException {
        if (requete.colonneRegroupee().isEmpty()) {
            return PointDeGraphique.de(new Cellule.Vide(), resultat.getBigDecimal(1));
        }
        NatureDeColonne nature = requete.granularite().estCalendaire() ? NatureDeColonne.DATE
                : requete.colonneRegroupee().orElseThrow().nature();
        return PointDeGraphique.de(LignesAnalytiques.cellule(resultat, 1, nature), resultat.getBigDecimal(2));
    }
}
