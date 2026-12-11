package ca.vinaitsolution.telesoin.persistance;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Traduction des types, valeurs par défaut et expressions de contrainte de PostgreSQL vers T-SQL (US-609-g, ADR-0228).
 *
 * <p>Liste fermée : ce qui n'est pas reconnu lève une erreur au lieu de passer tel quel, pour qu'aucune expression
 * PostgreSQL n'arrive dans le journal SQL Server sans avoir été lue. Les règles suivent l'inventaire 19 : {@code uuid}
 * en {@code uniqueidentifier}, {@code timestamp} sans fuseau en {@code datetime2(6)} (l'application y range l'UTC),
 * {@code text} en {@code nvarchar(max)}, booléens en {@code bit}.
 */
final class TraductionVersSqlServer {

    /** Mots réservés de T-SQL qu'une colonne du schéma porte : ils sont mis entre crochets dans le journal. */
    static final Set<String> MOTS_RESERVES = Set.of("add", "all", "alter", "and", "any", "as", "asc", "authorization",
            "backup", "begin", "between", "break", "browse", "bulk", "by", "cascade", "case", "check", "checkpoint",
            "close", "clustered", "coalesce", "collate", "column", "commit", "compute", "constraint", "contains",
            "containstable", "continue", "convert", "create", "cross", "current", "current_date", "current_time",
            "current_timestamp", "current_user", "cursor", "database", "dbcc", "deallocate", "declare", "default",
            "delete", "deny", "desc", "disk", "distinct", "distributed", "double", "drop", "dump", "else", "end",
            "errlvl", "escape", "except", "exec", "execute", "exists", "exit", "external", "fetch", "file",
            "fillfactor", "for", "foreign", "freetext", "freetexttable", "from", "full", "function", "goto", "grant",
            "group", "having", "holdlock", "identity", "identity_insert", "identitycol", "if", "in", "index", "inner",
            "insert", "intersect", "into", "is", "join", "key", "kill", "left", "like", "lineno", "load", "merge",
            "national", "nocheck", "nonclustered", "not", "null", "nullif", "of", "off", "offsets", "on", "open",
            "opendatasource", "openquery", "openrowset", "openxml", "option", "or", "order", "outer", "over",
            "percent", "pivot", "plan", "precision", "primary", "print", "proc", "procedure", "public", "raiserror",
            "read", "readtext", "reconfigure", "references", "replication", "restore", "restrict", "return", "revert",
            "revoke", "right", "rollback", "rowcount", "rowguidcol", "rule", "save", "schema", "securityaudit",
            "select", "semantickeyphrasetable", "semanticsimilaritydetailstable", "semanticsimilaritytable",
            "session_user", "set", "setuser", "shutdown", "some", "statistics", "system_user", "table", "tablesample",
            "textsize", "then", "to", "top", "tran", "transaction", "trigger", "truncate", "try_convert", "tsequal",
            "union", "unique", "unpivot", "update", "updatetext", "use", "user", "values", "varying", "view",
            "waitfor", "when", "where", "while", "with", "within", "writetext");

    private static final Pattern VARCHAR = Pattern.compile("character varying\\((\\d+)\\)");
    private static final Pattern CHAR = Pattern.compile("character\\((\\d+)\\)");
    private static final Pattern NUMERIC = Pattern.compile("numeric\\((\\d+),(\\d+)\\)");
    private static final Pattern LISTE = Pattern.compile(
            "(\\(*[a-z_0-9]+\\)*(?:::text)?) (=|<>) (?:ANY|ALL) (?:\\(\\(ARRAY\\[([^]]*)]\\)::[a-z ]+\\[]\\)|\\(ARRAY\\[([^]]*)]\\))");
    private static final Pattern NOMBRE_TYPE = Pattern.compile("\\('(-?\\d+(?:\\.\\d+)?)'::[a-z ]+\\)(?:::[a-z ]+)?");
    private static final Pattern NOMBRE_CONVERTI = Pattern.compile("\\((-?\\d+(?:\\.\\d+)?)\\)::[a-z ]+");
    private static final Pattern CONVERSION = Pattern.compile(
            "::(?:character varying|text|numeric|integer|bigint|uuid|date|timestamp without time zone|bpchar)(?:\\[])?");
    private static final Pattern EXPRESSION_REGULIERE = Pattern.compile("(\\(*[a-z_]+\\)*) ~ '([^']*)'");
    private static final Pattern IDENTIFIANT_SEUL = Pattern.compile("\\(*([a-z_]+)\\)*");

    private TraductionVersSqlServer() {
    }

    /** Type T-SQL d'une colonne; {@code ascii} : code de la famille des établissements, en {@code varchar}. */
    static String type(String typePostgres, boolean ascii, boolean dansUneCle) {
        Matcher varchar = VARCHAR.matcher(typePostgres);
        if (varchar.matches()) {
            int longueur = Integer.parseInt(varchar.group(1));
            if (ascii) {
                return "varchar(" + longueur + ")";
            }
            // Au-delà de 4000, nvarchar n'a plus que max; varchar(max), dans le classement UTF-8 de la base, garde le
            // même texte Unicode, et c'est le type qu'Hibernate valide pour une chaîne de plus de 8000 caractères.
            return longueur > 4000 ? "varchar(max)" : "nvarchar(" + longueur + ")";
        }
        Matcher caractere = CHAR.matcher(typePostgres);
        if (caractere.matches()) {
            return (ascii ? "char(" : "nchar(") + caractere.group(1) + ")";
        }
        Matcher numeric = NUMERIC.matcher(typePostgres);
        if (numeric.matches()) {
            return "decimal(" + numeric.group(1) + "," + numeric.group(2) + ")";
        }
        return switch (typePostgres) {
            case "uuid" -> "uniqueidentifier";
            case "timestamp without time zone" -> "datetime2(6)";
            case "timestamp with time zone" -> "datetimeoffset(6)";
            case "time without time zone" -> "time(6)";
            case "date" -> "date";
            case "integer" -> "int";
            case "bigint" -> "bigint";
            case "smallint" -> "smallint";
            case "boolean" -> "bit";
            case "double precision" -> "float";
            case "bytea" -> "varbinary(max)";
            // Un texte de clé ou d'index ne peut être nvarchar(max) sur SQL Server : 450 caractères, la borne d'une
            // clé primaire (900 octets). Aucun texte de clé du schéma n'en approche.
            case "text" -> dansUneCle ? "nvarchar(450)" : "nvarchar(max)";
            default -> throw new IllegalArgumentException("Type PostgreSQL non traduit : " + typePostgres);
        };
    }

    /** Valeur par défaut en T-SQL. */
    static String defaut(String defautPostgres) {
        String valeur = defautPostgres.trim();
        if (valeur.equals("true")) {
            return "1";
        }
        if (valeur.equals("false")) {
            return "0";
        }
        if (valeur.matches("-?\\d+(\\.\\d+)?")) {
            return valeur;
        }
        if (valeur.equals("now()") || valeur.equals("CURRENT_TIMESTAMP")) {
            return "sysutcdatetime()";
        }
        if (valeur.equals("txid_current()")) {
            return "current_transaction_id()";
        }
        Matcher texte = Pattern.compile("'((?:[^']|'')*)'::character varying").matcher(valeur);
        if (texte.matches()) {
            return "N'" + texte.group(1) + "'";
        }
        throw new IllegalArgumentException("Valeur par défaut PostgreSQL non traduite : " + valeur);
    }

    /**
     * Expression booléenne d'une contrainte {@code check} ou d'un prédicat d'index, en T-SQL.
     *
     * @param colonnesBooleennes colonnes {@code boolean} de la table : nues dans PostgreSQL, comparées à 1 ici
     */
    static String expression(String expressionPostgres, Set<String> colonnesBooleennes) {
        String expression = expressionPostgres;
        if (expression.startsWith("CHECK (") && expression.endsWith(")")) {
            expression = expression.substring("CHECK (".length(), expression.length() - 1);
        }
        Matcher seul = IDENTIFIANT_SEUL.matcher(expression);
        if (seul.matches() && colonnesBooleennes.contains(seul.group(1))) {
            return seul.group(1) + " = 1";
        }
        Matcher liste = LISTE.matcher(expression);
        StringBuilder resultat = new StringBuilder();
        while (liste.find()) {
            String negation = liste.group(2).equals("<>") ? " not in (" : " in (";
            liste.appendReplacement(resultat,
                    Matcher.quoteReplacement(liste.group(1) + negation + (liste.group(3) != null ? liste.group(3) : liste.group(4)) + ")"));
        }
        liste.appendTail(resultat);
        expression = resultat.toString();
        expression = NOMBRE_TYPE.matcher(expression).replaceAll("$1");
        expression = NOMBRE_CONVERTI.matcher(expression).replaceAll("$1");
        expression = CONVERSION.matcher(expression).replaceAll("");
        expression = expression.replace("length(TRIM(BOTH FROM ", "len(trim(")
                .replace("char_length(", "len(")
                .replace("length(", "len(")
                .replace(" !~~ ", " not like ")
                .replace(" ~~ ", " like ")
                .replace(" = true)", " = 1)")
                .replace(" = false)", " = 0)")
                .replace(" <> true)", " <> 1)")
                .replace(" <> false)", " <> 0)")
                .replace("IS NOT NULL", "is not null")
                .replace("IS NULL", "is null")
                .replace(" AND ", " and ")
                .replace(" OR ", " or ")
                .replace("NOT ", "not ");
        Matcher regex = EXPRESSION_REGULIERE.matcher(expression);
        resultat = new StringBuilder();
        while (regex.find()) {
            regex.appendReplacement(resultat,
                    Matcher.quoteReplacement(regex.group(1) + " like '" + motif(regex.group(2)) + "'"));
        }
        regex.appendTail(resultat);
        expression = resultat.toString();
        verifierSansReste(expressionPostgres, expression);
        return ExpressionBooleenne.traduire(expression, colonnesBooleennes);
    }

    /**
     * Expression régulière ancrée, faite de littéraux et de classes répétées ({@code ^SOU-[0-9]{4}$}), en motif
     * {@code like}. Les intervalles de lettres sont énumérés : sous un classement sensible à la casse, {@code [a-z]}
     * de {@code like} suit l'ordre du classement et admet des majuscules.
     */
    static String motif(String regex) {
        if (!regex.startsWith("^") || !regex.endsWith("$")) {
            throw new IllegalArgumentException("Expression régulière non ancrée : " + regex);
        }
        String corps = regex.substring(1, regex.length() - 1);
        StringBuilder motif = new StringBuilder();
        Matcher element = Pattern.compile("\\[([^]]+)]\\{(\\d+)}|([A-Za-z0-9-])").matcher(corps);
        int position = 0;
        while (element.find()) {
            if (element.start() != position) {
                throw new IllegalArgumentException("Expression régulière non traduite : " + regex);
            }
            position = element.end();
            if (element.group(3) != null) {
                motif.append(element.group(3));
                continue;
            }
            String classe = "[" + enumerer(element.group(1)) + "]";
            motif.append(classe.repeat(Integer.parseInt(element.group(2))));
        }
        if (position != corps.length()) {
            throw new IllegalArgumentException("Expression régulière non traduite : " + regex);
        }
        return motif.toString();
    }

    private static String enumerer(String classe) {
        StringBuilder caracteres = new StringBuilder();
        for (int i = 0; i < classe.length(); i++) {
            if (i + 2 < classe.length() && classe.charAt(i + 1) == '-') {
                for (char c = classe.charAt(i); c <= classe.charAt(i + 2); c++) {
                    caracteres.append(c);
                }
                i += 2;
            } else {
                caracteres.append(classe.charAt(i));
            }
        }
        return caracteres.toString();
    }

    private static void verifierSansReste(String origine, String traduite) {
        String sansTexte = traduite.replaceAll("'(?:[^']|'')*'", "''").toLowerCase(Locale.ROOT);
        for (String reste : new String[] {"::", "array", " any ", " all ", "~", "trim(both", " true", " false",
                "distinct from", "now()"}) {
            if (sansTexte.contains(reste)) {
                throw new IllegalArgumentException("Expression PostgreSQL non traduite (" + reste + ") : " + origine);
            }
        }
    }

    /** Identifiant tel qu'il s'écrit en T-SQL : entre crochets s'il est réservé. */
    static String identifiant(String nom) {
        return MOTS_RESERVES.contains(nom.toLowerCase(Locale.ROOT)) ? "[" + nom + "]" : nom;
    }
}
