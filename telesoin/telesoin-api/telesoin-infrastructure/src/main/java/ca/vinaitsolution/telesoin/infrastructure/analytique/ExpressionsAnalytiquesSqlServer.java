package ca.vinaitsolution.telesoin.infrastructure.analytique;

import java.util.List;

/**
 * SQL Server et Azure SQL (US-609-f, ADR-0227) :
 * <ul>
 *   <li>pas de {@code group by} par rang : l'expression se répète;</li>
 *   <li>pas de {@code nulls last} : un premier critère d'ordre range les vides après les autres;</li>
 *   <li>{@code avg} d'un entier rend un entier : la colonne passe d'abord en décimal, comme le {@code numeric} que
 *       rend PostgreSQL;</li>
 *   <li>une limite exige un {@code order by} : sans regroupement (une ligne), un ordre neutre;</li>
 *   <li>{@code charindex} au lieu de {@code strpos}, et {@code datefromparts} au lieu de {@code date_trunc}.</li>
 * </ul>
 */
final class ExpressionsAnalytiquesSqlServer implements ExpressionsAnalytiques {

    @Override
    public String contient(String colonne) {
        return "charindex(lower(?), lower(" + texte(colonne) + ")) > 0";
    }

    @Override
    public String texte(String colonne) {
        return "cast(" + colonne + " as nvarchar(4000))";
    }

    @Override
    public String jour(String colonne) {
        return "cast(" + colonne + " as date)";
    }

    @Override
    public String mois(String colonne) {
        return "datefromparts(year(" + colonne + "), month(" + colonne + "), 1)";
    }

    @Override
    public String annee(String colonne) {
        return "datefromparts(year(" + colonne + "), 1, 1)";
    }

    @Override
    public String moyenne(String colonne) {
        return "round(avg(cast(" + colonne + " as decimal(38, 6))), 2)";
    }

    @Override
    public String regrouperSur(List<String> expressions) {
        return "group by " + String.join(", ", expressions);
    }

    @Override
    public String ordonnerVidesEnDernier(String expression) {
        return "order by case when " + expression + " is null then 1 else 0 end, " + expression;
    }

    @Override
    public String ordreAvantUneLimite() {
        return "order by (select null) ";
    }
}
