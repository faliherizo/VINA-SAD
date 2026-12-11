package ca.vinaitsolution.telesoin.infrastructure.analytique;

import ca.vinaitsolution.telesoin.infrastructure.sgbd.Sgbd;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.SgbdNonPrisEnCharge;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Les fragments des requêtes analytiques qui s'écrivent autrement d'un SGBD à l'autre (critère 11.3; US-609-f,
 * ADR-0227) : conversion en texte, découpage du calendrier, moyenne, regroupement et ordre des vides.
 *
 * <p>Chaque méthode reçoit des identifiants déjà cités par {@link RequeteSqlAnalytique#cite} ou des expressions faites
 * de ceux-ci, jamais une valeur : les valeurs restent liées. Les bornes de page et de limite viennent du dialecte
 * ({@code DialecteSql}), commun à tous les adaptateurs. Un SGBD de plus, c'est une implantation de plus dans
 * {@link #IMPLANTATIONS}, sans toucher aux constructeurs de requêtes.
 */
interface ExpressionsAnalytiques {

    Map<Sgbd, ExpressionsAnalytiques> IMPLANTATIONS = Collections.unmodifiableMap(new EnumMap<>(Map.of(
            Sgbd.POSTGRESQL, new ExpressionsAnalytiquesPostgres(),
            Sgbd.SQL_SERVER, new ExpressionsAnalytiquesSqlServer())));

    /** Les fragments du SGBD servi. */
    static ExpressionsAnalytiques pour(Sgbd sgbd) {
        return Optional.ofNullable(IMPLANTATIONS.get(sgbd))
                .orElseThrow(() -> new SgbdNonPrisEnCharge(sgbd.nomDeConfiguration()));
    }

    /** Prédicat « la colonne, en texte, contient la valeur liée », sans égard à la casse. */
    String contient(String colonne);

    /** La colonne convertie en texte, pour une égalité de texte. */
    String texte(String colonne);

    /** Le jour (date) d'un instant. */
    String jour(String colonne);

    /** Le premier jour du mois de la colonne, en date. */
    String mois(String colonne);

    /** Le premier jour de l'année de la colonne, en date. */
    String annee(String colonne);

    /** Moyenne arrondie à deux décimales, sans division entière. */
    String moyenne(String colonne);

    /** Clause de regroupement sur les premières colonnes du résultat, dont voici les expressions dans l'ordre. */
    String regrouperSur(List<String> expressions);

    /** Clause d'ordre sur la seule colonne regroupée, les groupes vides en dernier. */
    String ordonnerVidesEnDernier(String expression);

    /** Ordre à poser avant une limite quand rien n'est regroupé (une seule ligne) : vide si le SGBD n'en exige pas. */
    String ordreAvantUneLimite();
}
