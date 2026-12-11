package ca.vinaitsolution.telesoin.infrastructure.analytique;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * PostgreSQL : le texte qu'écrivaient les constructeurs de requêtes analytiques avant le portage (US-609-f), à l'octet
 * près — {@code ::text}, {@code date_trunc}, {@code group by 1}, {@code nulls last}.
 */
final class ExpressionsAnalytiquesPostgres implements ExpressionsAnalytiques {

    @Override
    public String contient(String colonne) {
        return "strpos(lower(" + texte(colonne) + "), lower(?)) > 0";
    }

    @Override
    public String texte(String colonne) {
        return colonne + "::text";
    }

    @Override
    public String jour(String colonne) {
        return "(" + colonne + ")::date";
    }

    @Override
    public String mois(String colonne) {
        return "date_trunc('month', " + colonne + ")::date";
    }

    @Override
    public String annee(String colonne) {
        return "date_trunc('year', " + colonne + ")::date";
    }

    @Override
    public String moyenne(String colonne) {
        return "round(avg(" + colonne + "), 2)";
    }

    @Override
    public String regrouperSur(List<String> expressions) {
        return "group by " + IntStream.rangeClosed(1, expressions.size()).mapToObj(Integer::toString)
                .collect(Collectors.joining(", "));
    }

    @Override
    public String ordonnerVidesEnDernier(String expression) {
        return "order by 1 nulls last";
    }

    @Override
    public String ordreAvantUneLimite() {
        return "";
    }
}
