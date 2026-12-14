package ca.vinaitsolution.telesoin.persistance;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Traduction des types, valeurs par défaut et expressions de contrainte de PostgreSQL vers Oracle Database 23ai
 * (US-609-i, ADR-0260).
 *
 * <p>Liste fermée, comme {@link TraductionVersSqlServer} : ce qui n'est pas reconnu lève une erreur au lieu de passer
 * tel quel. Les règles sont celles de l'ADR-0260 et de l'inventaire 21 : {@code uuid} en {@code raw(16)} (le type
 * qu'Hibernate attend d'un {@code UUID} sur Oracle), {@code timestamp} sans fuseau en {@code timestamp(6)} (l'UTC de
 * l'application), {@code time} en {@code timestamp(6)} (Oracle n'a pas de type heure; c'est celui qu'Hibernate valide
 * pour un {@code LocalTime}), {@code text} en {@code clob} (sans borne, comme PostgreSQL), {@code bytea} en
 * {@code blob}, booléens en {@code boolean} natif (23ai). Oracle n'a pas d'expression booléenne de moins que
 * PostgreSQL : les colonnes booléennes nues et les égalités de prédicats y passent telles quelles.
 */
final class TraductionVersOracle {

    /**
     * Plus long texte qu'une clé ou un index peut porter : un {@code clob} ne s'indexe pas, et {@code varchar2} se
     * borne à 4000 octets sous {@code max_string_size = standard} (le réglage d'Oracle Free), soit 1000 caractères
     * de quatre octets au plus en AL32UTF8. Aucun texte de clé du schéma n'en approche.
     */
    static final int TEXTE_DE_CLE = 1000;

    /** Au-delà, un {@code varchar} de PostgreSQL ne tient plus dans les 4000 octets de {@code varchar2}. */
    private static final int VARCHAR2_EN_CARACTERES = 4000;

    private static final Pattern VARCHAR = Pattern.compile("character varying\\((\\d+)\\)");
    private static final Pattern CHAR = Pattern.compile("character\\((\\d+)\\)");
    private static final Pattern NUMERIC = Pattern.compile("numeric\\((\\d+),(\\d+)\\)");
    private static final Pattern LISTE = Pattern.compile(
            "(\\(*[a-z_0-9]+\\)*(?:::text)?) (=|<>) (?:ANY|ALL) (?:\\(\\(ARRAY\\[([^]]*)]\\)::[a-z ]+\\[]\\)|\\(ARRAY\\[([^]]*)]\\))");
    private static final Pattern NOMBRE_TYPE = Pattern.compile("\\('(-?\\d+(?:\\.\\d+)?)'::[a-z ]+\\)(?:::[a-z ]+)?");
    private static final Pattern NOMBRE_CONVERTI = Pattern.compile("\\((-?\\d+(?:\\.\\d+)?)\\)::[a-z ]+");
    private static final Pattern CONVERSION = Pattern.compile(
            "::(?:character varying|text|numeric|integer|bigint|uuid|date|timestamp without time zone|bpchar)(?:\\[])?");
    private static final Pattern EXPRESSION_REGULIERE =
            Pattern.compile("(\\([a-z_]+\\)|[a-z_]+) (!?)~(\\*?) '((?:[^']|'')*)'");
    private static final Pattern TEXTE_VIDE_DIFFERENT = Pattern.compile(" <> ''");
    private static final Pattern TEXTE_VIDE_EGAL = Pattern.compile(" = ''");
    private static final Pattern TEXTE_VIDE = Pattern.compile("[\\s(,=<>]''[\\s),]");

    /**
     * Valeur par défaut « chaîne vide » : Oracle la lirait nulle (ADR-0260). Le rédacteur ne l'écrit pas, et la
     * relève pour la politique de la chaîne vide (inventaire 21).
     */
    static final String VIDE = "''";

    private TraductionVersOracle() {
    }

    /** Type Oracle d'une colonne; {@code dansUneCle} : la colonne entre dans une clé ou un index. */
    static String type(String typePostgres, boolean dansUneCle) {
        Matcher varchar = VARCHAR.matcher(typePostgres);
        if (varchar.matches()) {
            int longueur = Integer.parseInt(varchar.group(1));
            return longueur > VARCHAR2_EN_CARACTERES ? "clob" : "varchar2(" + longueur + " char)";
        }
        Matcher caractere = CHAR.matcher(typePostgres);
        if (caractere.matches()) {
            return "char(" + caractere.group(1) + " char)";
        }
        Matcher numeric = NUMERIC.matcher(typePostgres);
        if (numeric.matches()) {
            return "number(" + numeric.group(1) + "," + numeric.group(2) + ")";
        }
        return switch (typePostgres) {
            case "uuid" -> "raw(16)";
            case "timestamp without time zone", "time without time zone" -> "timestamp(6)";
            // Oracle refuse « with time zone » dans une clé (ORA-02329); « with local time zone » garde l'instant.
            case "timestamp with time zone" -> dansUneCle ? "timestamp(6) with local time zone"
                    : "timestamp(6) with time zone";
            case "date" -> "date";
            case "integer" -> "number(10)";
            case "bigint" -> "number(19)";
            case "smallint" -> "number(5)";
            case "boolean" -> "boolean";
            case "double precision" -> "float(53)";
            case "bytea" -> "blob";
            case "text" -> dansUneCle ? "varchar2(" + TEXTE_DE_CLE + " char)" : "clob";
            default -> throw new IllegalArgumentException("Type PostgreSQL non traduit : " + typePostgres);
        };
    }

    /**
     * Valeur par défaut en Oracle; {@code null} si PostgreSQL la tire d'une fonction qu'une valeur par défaut d'Oracle
     * ne peut appeler — l'application fournit alors la valeur, comme sur SQL Server.
     */
    static String defaut(String defautPostgres, String typeOracle) {
        String valeur = defautPostgres.trim();
        if (valeur.equals("true") || valeur.equals("false") || valeur.matches("-?\\d+(\\.\\d+)?")) {
            return valeur;
        }
        if (valeur.equals("now()") || valeur.equals("CURRENT_TIMESTAMP")) {
            return typeOracle.endsWith("with time zone") ? "systimestamp" : "sys_extract_utc(systimestamp)";
        }
        if (valeur.equals("CURRENT_DATE")) {
            return "trunc(sys_extract_utc(systimestamp))";
        }
        if (valeur.equals("gen_random_uuid()")) {
            return "sys_guid()";
        }
        if (valeur.equals("txid_current()")) {
            // ancre_du_journal.transaction_de_pose (082) : une valeur par défaut d'Oracle ne peut appeler
            // dbms_transaction. La colonne est facultative; la garde de l'épuration qui la pose et la lit est
            // procédurale, et arrive avec elle (sous-lot i-2, inventaire 21).
            return null;
        }
        Matcher texte = Pattern.compile("'((?:[^']|'')*)'::(?:character varying|text|bpchar)").matcher(valeur);
        if (texte.matches()) {
            return texte.group(1).isEmpty() ? VIDE : "'" + texte.group(1) + "'";
        }
        throw new IllegalArgumentException("Valeur par défaut PostgreSQL non traduite : " + valeur);
    }

    /**
     * Expression booléenne d'une contrainte {@code check} ou d'un prédicat d'index, en Oracle.
     *
     * <p>Une comparaison à la chaîne vide devient un test de nullité : Oracle range {@code ''} comme {@code null}, et
     * {@code trim(x) <> ''} y serait toujours inconnu — donc admis par la contrainte. {@code trim(x) is not null} dit
     * la même règle qu'à PostgreSQL : un texte fait d'espaces seulement est refusé.
     */
    static String expression(String expressionPostgres) {
        String expression = expressionPostgres;
        if (expression.startsWith("CHECK (") && expression.endsWith(")")) {
            expression = expression.substring("CHECK (".length(), expression.length() - 1);
        }
        Matcher liste = LISTE.matcher(expression);
        StringBuilder resultat = new StringBuilder();
        while (liste.find()) {
            String negation = liste.group(2).equals("<>") ? " not in (" : " in (";
            liste.appendReplacement(resultat, Matcher.quoteReplacement(liste.group(1) + negation
                    + (liste.group(3) != null ? liste.group(3) : liste.group(4)) + ")"));
        }
        liste.appendTail(resultat);
        expression = resultat.toString();
        expression = NOMBRE_TYPE.matcher(expression).replaceAll("$1");
        expression = NOMBRE_CONVERTI.matcher(expression).replaceAll("$1");
        expression = CONVERSION.matcher(expression).replaceAll("");
        expression = TEXTE_VIDE_DIFFERENT.matcher(expression).replaceAll(" is not null");
        expression = TEXTE_VIDE_EGAL.matcher(expression).replaceAll(" is null");
        expression = expression.replace("TRIM(BOTH FROM ", "trim(")
                .replace("btrim(", "trim(")
                .replace("char_length(", "length(")
                .replace("octet_length(", "lengthb(")
                .replace(" !~~ ", " not like ")
                .replace(" ~~ ", " like ")
                .replace("IS NOT NULL", "is not null")
                .replace("IS NULL", "is null")
                .replace(" AND ", " and ")
                .replace(" OR ", " or ")
                .replace("NOT ", "not ");
        Matcher regex = EXPRESSION_REGULIERE.matcher(expression);
        resultat = new StringBuilder();
        while (regex.find()) {
            String appel = "regexp_like(" + regex.group(1) + ", '" + regex.group(4) + "'"
                    + (regex.group(3).isEmpty() ? "" : ", 'i'") + ")";
            regex.appendReplacement(resultat, Matcher.quoteReplacement(
                    (regex.group(2).isEmpty() ? "" : "not ") + appel));
        }
        regex.appendTail(resultat);
        expression = resultat.toString();
        verifierSansReste(expressionPostgres, expression);
        return expression;
    }

    private static void verifierSansReste(String origine, String traduite) {
        if (TEXTE_VIDE.matcher(traduite).find()) {
            throw new IllegalArgumentException("Chaîne vide, nulle sur Oracle (ADR-0260) : " + origine);
        }
        String sansTexte = traduite.replaceAll("'(?:[^']|'')*'", "''").toLowerCase(Locale.ROOT);
        for (String reste : new String[] {"::", "array", " any ", " all ", "~", "trim(both", "distinct from",
                "now()"}) {
            if (sansTexte.contains(reste)) {
                throw new IllegalArgumentException("Expression PostgreSQL non traduite (" + reste + ") : " + origine);
            }
        }
    }

    /** Identifiant tel qu'il s'écrit en Oracle : aucun nom du schéma n'est un mot réservé d'Oracle. */
    static String identifiant(String nom) {
        return nom;
    }
}
