package ca.vinaitsolution.telesoin.infrastructure.analytique;

import ca.vinaitsolution.telesoin.domain.analytique.ColonneAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.NatureDeColonne;
import ca.vinaitsolution.telesoin.domain.analytique.RequeteDeGraphique;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.util.ArrayList;
import java.util.List;

/**
 * La requête SQL agrégée d'un graphique de tableau de bord (critère 11.3, ADR-0139) : <strong>paramétrée</strong>,
 * comme celle du constructeur de rapports ({@link RequeteSqlAnalytique}).
 *
 * <p>Seuls entrent dans le texte : des identifiants de la liste blanche cités, des fonctions d'agrégat et des
 * découpages du calendrier codés ici. Les valeurs des filtres et la limite sont liées. Deux colonnes au résultat :
 * {@code groupe} (absente pour un indicateur) puis {@code valeur}; les groupes sont rendus dans leur ordre, les vides
 * en dernier. Le texte suit le SGBD servi (US-609-f, ADR-0227), comme celui du constructeur de rapports.
 *
 * @param parametres valeurs à lier, dans l'ordre des {@code ?}
 */
record RequeteSqlDeGraphique(String sql, List<Object> parametres) {

    RequeteSqlDeGraphique {
        parametres = List.copyOf(parametres);
    }

    static RequeteSqlDeGraphique pour(RequeteDeGraphique requete, DialecteSql dialecte) {
        ExpressionsAnalytiques expressions = ExpressionsAnalytiques.pour(dialecte.sgbd());
        List<Object> parametres = new ArrayList<>();
        StringBuilder sql = new StringBuilder("select ");
        String groupe = requete.colonneRegroupee().map(colonne -> groupe(colonne, requete, expressions)).orElse("");
        if (!groupe.isEmpty()) {
            sql.append(groupe).append(" as \"groupe\", ");
        }
        sql.append(valeur(requete, expressions)).append(" as \"valeur\" from analytique.")
                .append(RequeteSqlAnalytique.cite(requete.vue().nom()));
        List<String> conditions = requete.filtres().stream()
                .map(filtre -> RequeteSqlAnalytique.condition(filtre, parametres, expressions)).toList();
        if (!conditions.isEmpty()) {
            sql.append(" where ").append(String.join(" and ", conditions));
        }
        if (groupe.isEmpty()) {
            sql.append(' ').append(expressions.ordreAvantUneLimite());
        } else {
            sql.append(' ').append(expressions.regrouperSur(List.of(groupe))).append(' ')
                    .append(expressions.ordonnerVidesEnDernier(groupe)).append(' ');
        }
        sql.append(dialecte.limiter("?"));
        parametres.add(requete.lignesALire());
        return new RequeteSqlDeGraphique(sql.toString(), parametres);
    }

    /* Un instant est rangé en UTC : son jour, son mois et son année sont ceux du temps universel. */
    private static String groupe(ColonneAnalytique colonne, RequeteDeGraphique requete,
                                 ExpressionsAnalytiques expressions) {
        String cite = RequeteSqlAnalytique.cite(colonne.nom());
        return switch (requete.granularite()) {
            case VALEUR -> cite;
            case JOUR -> colonne.nature() == NatureDeColonne.INSTANT ? expressions.jour(cite) : cite;
            case MOIS -> expressions.mois(cite);
            case ANNEE -> expressions.annee(cite);
        };
    }

    private static String valeur(RequeteDeGraphique requete, ExpressionsAnalytiques expressions) {
        String mesuree = requete.colonneMesuree().map(colonne -> RequeteSqlAnalytique.cite(colonne.nom())).orElse("");
        return switch (requete.agregat()) {
            case COMPTE -> "count(*)";
            case SOMME -> "sum(" + mesuree + ")";
            case MOYENNE -> expressions.moyenne(mesuree);
            case MINIMUM -> "min(" + mesuree + ")";
            case MAXIMUM -> "max(" + mesuree + ")";
        };
    }
}
