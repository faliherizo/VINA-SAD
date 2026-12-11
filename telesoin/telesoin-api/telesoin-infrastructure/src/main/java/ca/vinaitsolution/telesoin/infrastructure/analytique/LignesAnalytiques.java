package ca.vinaitsolution.telesoin.infrastructure.analytique;

import ca.vinaitsolution.telesoin.domain.analytique.Cellule;
import ca.vinaitsolution.telesoin.domain.analytique.ColonneAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.NatureDeColonne;
import ca.vinaitsolution.telesoin.domain.analytique.PageDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.RequeteAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.ResultatAnalytique;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Exécute une requête analytique sur une connexion et lit ses lignes en cellules typées (critère 11.3, ADR-0098).
 *
 * <p>Partagé par la lecture de l'application et par celle du flux sous un compte de lecture : les deux rendent les
 * mêmes lignes pour la même requête, seule la connexion diffère.
 */
final class LignesAnalytiques {

    /** Au-delà, la base interrompt la lecture : une vue analytique ne doit pas tenir la base de production. */
    static final int DELAI_EN_SECONDES = 30;

    /** Types d'horodatage à décalage, tels que les nomment les pilotes de PostgreSQL et de SQL Server. */
    private static final Set<String> INSTANTS_A_DECALAGE = Set.of("timestamptz", "datetimeoffset");

    private LignesAnalytiques() {
    }

    static ResultatAnalytique lire(Connection connexion, RequeteAnalytique requete, PageDeLecture page,
                                   DialecteSql dialecte) throws SQLException {
        RequeteSqlAnalytique sql = RequeteSqlAnalytique.pour(requete, page, dialecte);
        List<NatureDeColonne> natures = Stream.concat(requete.colonnes().stream().map(ColonneAnalytique::nature),
                requete.compter() ? Stream.of(NatureDeColonne.NOMBRE) : Stream.empty()).toList();
        List<List<Cellule>> lignes = new ArrayList<>();
        try (PreparedStatement instruction = connexion.prepareStatement(sql.sql())) {
            instruction.setQueryTimeout(DELAI_EN_SECONDES);
            for (int rang = 0; rang < sql.parametres().size(); rang++) {
                instruction.setObject(rang + 1, sql.parametres().get(rang));
            }
            try (ResultSet resultat = instruction.executeQuery()) {
                while (resultat.next()) {
                    lignes.add(ligne(resultat, natures));
                }
            }
        }
        boolean suite = lignes.size() > page.taille();
        return new ResultatAnalytique(requete.entetes(), suite ? lignes.subList(0, page.taille()) : lignes, suite);
    }

    private static List<Cellule> ligne(ResultSet resultat, List<NatureDeColonne> natures) throws SQLException {
        List<Cellule> cellules = new ArrayList<>(natures.size());
        for (int rang = 0; rang < natures.size(); rang++) {
            cellules.add(cellule(resultat, rang + 1, natures.get(rang)));
        }
        return cellules;
    }

    static Cellule cellule(ResultSet resultat, int rang, NatureDeColonne nature) throws SQLException {
        if (resultat.getObject(rang) == null) {
            return new Cellule.Vide();
        }
        return switch (nature) {
            case TEXTE -> new Cellule.Texte(resultat.getString(rang));
            case NOMBRE -> new Cellule.Nombre(resultat.getBigDecimal(rang));
            case DATE -> new Cellule.Jour(resultat.getObject(rang, LocalDate.class));
            case INSTANT -> new Cellule.Moment(instant(resultat, rang));
            case BOOLEEN -> new Cellule.Booleen(resultat.getBoolean(rang));
        };
    }

    /* Les instants sont rangés en UTC, sans fuseau; un horodatage avec fuseau se lit tel quel. */
    private static java.time.Instant instant(ResultSet resultat, int rang) throws SQLException {
        if (INSTANTS_A_DECALAGE.contains(resultat.getMetaData().getColumnTypeName(rang))) {
            return resultat.getObject(rang, OffsetDateTime.class).toInstant();
        }
        return resultat.getObject(rang, LocalDateTime.class).toInstant(ZoneOffset.UTC);
    }
}
