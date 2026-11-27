package ca.vinaitsolution.telesoin.infrastructure.analytique;

import ca.vinaitsolution.telesoin.domain.analytique.ColonneAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.NatureDeColonne;
import ca.vinaitsolution.telesoin.domain.analytique.PageDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.RequeteAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.ValeurDeFiltre;
import ca.vinaitsolution.telesoin.domain.rapport.OperateurDeFiltre;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * La requête SQL d'une lecture analytique (critère 11.3, ADR-0098) : <strong>paramétrée</strong>.
 *
 * <p>Les seuls fragments écrits dans le texte sont des identifiants de la liste blanche — vue et colonnes du
 * catalogue, contraintes à {@code [a-z_][a-z0-9_]*} par le domaine — cités entre guillemets, et des opérateurs
 * codés ici. Toute valeur saisie est liée comme paramètre. La page demande une ligne de plus que sa taille, pour
 * savoir s'il en reste.
 *
 * @param parametres valeurs à lier, dans l'ordre des {@code ?}
 */
record RequeteSqlAnalytique(String sql, List<Object> parametres) {

    RequeteSqlAnalytique {
        parametres = List.copyOf(parametres);
    }

    static RequeteSqlAnalytique pour(RequeteAnalytique requete, PageDeLecture page) {
        List<Object> parametres = new ArrayList<>();
        String colonnes = requete.colonnes().stream().map(colonne -> cite(colonne.nom()))
                .collect(Collectors.joining(", "));
        StringBuilder sql = new StringBuilder("select ").append(colonnes);
        if (requete.compter()) {
            sql.append(", count(*) as ").append(cite(RequeteAnalytique.COMPTE));
        }
        sql.append(" from analytique.").append(cite(requete.vue().nom()));
        List<String> conditions = requete.filtres().stream().map(filtre -> condition(filtre, parametres)).toList();
        if (!conditions.isEmpty()) {
            sql.append(" where ").append(String.join(" and ", conditions));
        }
        String rangs = IntStream.rangeClosed(1, requete.colonnes().size()).mapToObj(Integer::toString)
                .collect(Collectors.joining(", "));
        if (requete.compter()) {
            sql.append(" group by ").append(rangs);
        }
        sql.append(" order by ").append(rangs).append(" limit ? offset ?");
        parametres.add(page.taille() + 1);
        parametres.add(page.decalage());
        return new RequeteSqlAnalytique(sql.toString(), parametres);
    }

    static String cite(String identifiant) {
        if (!identifiant.matches("[a-z_][a-z0-9_]{0,62}")) {
            throw new IllegalArgumentException("Identifiant hors liste blanche : " + identifiant);
        }
        return '"' + identifiant + '"';
    }

    /** Le prédicat paramétré d'un filtre vérifié; partagé avec les graphiques (ADR-0139). */
    static String condition(RequeteAnalytique.Filtre filtre, List<Object> parametres) {
        ColonneAnalytique colonne = filtre.colonne();
        String cite = cite(colonne.nom());
        ValeurDeFiltre valeur = filtre.valeur();
        if (colonne.nature() == NatureDeColonne.INSTANT) {
            return conditionSurUnInstant(cite, filtre.operateur(), ((ValeurDeFiltre.Jour) valeur).valeur(), parametres);
        }
        parametres.add(lie(valeur));
        return switch (filtre.operateur()) {
            case CONTIENT -> "strpos(lower(" + cite + "::text), lower(?)) > 0";
            case EGAL -> (colonne.nature() == NatureDeColonne.TEXTE ? cite + "::text" : cite) + " = ?";
            case AU_MOINS -> cite + " >= ?";
            case AU_PLUS -> cite + " <= ?";
        };
    }

    /* Un instant se compare par jours (UTC) : « égal » retient la journée entière, « au plus » l'inclut aussi. */
    private static String conditionSurUnInstant(String cite, OperateurDeFiltre operateur, LocalDate jour,
                                                List<Object> parametres) {
        return switch (operateur) {
            case AU_MOINS -> {
                parametres.add(jour.atStartOfDay());
                yield cite + " >= ?";
            }
            case AU_PLUS -> {
                parametres.add(jour.plusDays(1).atStartOfDay());
                yield cite + " < ?";
            }
            default -> {
                parametres.add(jour.atStartOfDay());
                parametres.add(jour.plusDays(1).atStartOfDay());
                yield "(" + cite + " >= ? and " + cite + " < ?)";
            }
        };
    }

    private static Object lie(ValeurDeFiltre valeur) {
        return switch (valeur) {
            case ValeurDeFiltre.Texte texte -> texte.valeur();
            case ValeurDeFiltre.Nombre nombre -> nombre.valeur();
            case ValeurDeFiltre.Jour jour -> jour.valeur();
            case ValeurDeFiltre.Booleen booleen -> booleen.valeur();
        };
    }
}
