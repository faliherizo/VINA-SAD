package ca.vinaitsolution.telesoin.infrastructure.analytique;

import ca.vinaitsolution.telesoin.domain.analytique.ColonneAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.NatureDeColonne;
import ca.vinaitsolution.telesoin.domain.analytique.RequeteDeGraphique;
import java.util.ArrayList;
import java.util.List;

/**
 * La requête SQL agrégée d'un graphique de tableau de bord (critère 11.3, ADR-0139) : <strong>paramétrée</strong>,
 * comme celle du constructeur de rapports ({@link RequeteSqlAnalytique}).
 *
 * <p>Seuls entrent dans le texte : des identifiants de la liste blanche cités, des fonctions d'agrégat et des
 * découpages du calendrier codés ici. Les valeurs des filtres et la limite sont liées. Deux colonnes au résultat :
 * {@code groupe} (absente pour un indicateur) puis {@code valeur}; les groupes sont rendus dans leur ordre, les vides
 * en dernier.
 *
 * @param parametres valeurs à lier, dans l'ordre des {@code ?}
 */
record RequeteSqlDeGraphique(String sql, List<Object> parametres) {

    RequeteSqlDeGraphique {
        parametres = List.copyOf(parametres);
    }

    static RequeteSqlDeGraphique pour(RequeteDeGraphique requete) {
        List<Object> parametres = new ArrayList<>();
        StringBuilder sql = new StringBuilder("select ");
        requete.colonneRegroupee().ifPresent(colonne -> sql.append(groupe(colonne, requete)).append(" as \"groupe\", "));
        sql.append(valeur(requete)).append(" as \"valeur\" from analytique.")
                .append(RequeteSqlAnalytique.cite(requete.vue().nom()));
        List<String> conditions = requete.filtres().stream()
                .map(filtre -> RequeteSqlAnalytique.condition(filtre, parametres)).toList();
        if (!conditions.isEmpty()) {
            sql.append(" where ").append(String.join(" and ", conditions));
        }
        if (requete.colonneRegroupee().isPresent()) {
            sql.append(" group by 1 order by 1 nulls last");
        }
        sql.append(" limit ?");
        parametres.add(requete.lignesALire());
        return new RequeteSqlDeGraphique(sql.toString(), parametres);
    }

    /* Un instant est rangé en UTC : son jour, son mois et son année sont ceux du temps universel. */
    private static String groupe(ColonneAnalytique colonne, RequeteDeGraphique requete) {
        String cite = RequeteSqlAnalytique.cite(colonne.nom());
        return switch (requete.granularite()) {
            case VALEUR -> cite;
            case JOUR -> colonne.nature() == NatureDeColonne.INSTANT ? "(" + cite + ")::date" : cite;
            case MOIS -> "date_trunc('month', " + cite + ")::date";
            case ANNEE -> "date_trunc('year', " + cite + ")::date";
        };
    }

    private static String valeur(RequeteDeGraphique requete) {
        String mesuree = requete.colonneMesuree().map(colonne -> RequeteSqlAnalytique.cite(colonne.nom())).orElse("");
        return switch (requete.agregat()) {
            case COMPTE -> "count(*)";
            case SOMME -> "sum(" + mesuree + ")";
            case MOYENNE -> "round(avg(" + mesuree + "), 2)";
            case MINIMUM -> "min(" + mesuree + ")";
            case MAXIMUM -> "max(" + mesuree + ")";
        };
    }
}
