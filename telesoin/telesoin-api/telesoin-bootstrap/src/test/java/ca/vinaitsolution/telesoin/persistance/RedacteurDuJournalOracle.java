package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.persistance.SchemaPostgres.Colonne;
import ca.vinaitsolution.telesoin.persistance.SchemaPostgres.Contrainte;
import ca.vinaitsolution.telesoin.persistance.SchemaPostgres.Index;
import ca.vinaitsolution.telesoin.persistance.SchemaPostgres.Table;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Rédige le schéma métier d'Oracle Database 23ai à partir du schéma que l'historique PostgreSQL laisse (US-609-i-1,
 * ADR-0260), comme {@link RedacteurDuJournalSqlServer} l'a fait pour SQL Server (ADR-0228).
 *
 * <p>Une base Oracle part de l'état final de l'historique PostgreSQL : ce rédacteur le lit au catalogue d'une base
 * PostgreSQL migrée et en écrit quatre fichiers Liquibase, relus puis versionnés sous {@code db/oracle} :
 * <ul>
 *   <li>400 — tables, clés primaires, unicités, contraintes {@code check}, valeurs par défaut, commentaires;</li>
 *   <li>401 — données de référence (ce que l'historique insère hors du contexte {@code demo});</li>
 *   <li>402 — cohorte de démonstration (contexte {@code demo});</li>
 *   <li>403 — clés étrangères et index, posés après les données.</li>
 * </ul>
 * Toutes les tables du schéma {@code public} sont portées d'un coup, sauf celle du fichier portable 251. Les mécanismes
 * procéduraux — cloisonnement par VPD, ajout seul, gardes à condition, historisation, vues analytiques — ne se
 * dérivent pas d'un catalogue : ils sont écrits à la main dans les sous-lots suivants (inventaire 21).
 *
 * <p>Deux règles propres à Oracle (ADR-0260) :
 * <ul>
 *   <li>Oracle range la chaîne vide comme {@code null}. Une donnée vide d'une colonne facultative s'écrit donc
 *   {@code null}; dans une colonne obligatoire, le rédacteur refuse d'écrire et nomme la colonne : la règle se
 *   tranche dans le domaine, pas dans le journal.</li>
 *   <li>Une unicité PostgreSQL admet plusieurs lignes dès qu'une de ses colonnes est nulle; un index unique d'Oracle
 *   compare les nuls d'une clé partiellement renseignée. Une unicité sur des colonnes facultatives, et un index unique
 *   partiel, deviennent un index unique sur des expressions {@code case when … then colonne end} : la ligne qui n'est
 *   pas concernée n'a que des nuls, qu'Oracle n'indexe pas — la même règle.</li>
 * </ul>
 */
final class RedacteurDuJournalOracle {

    private static final DateTimeFormatter HORODATAGE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSSSSS");
    private static final int LIGNES_PAR_INSERTION = 100;
    /** Un littéral de texte d'Oracle se borne à 4000 octets : un long texte se concatène par morceaux. */
    private static final int CARACTERES_PAR_MORCEAU = 1000;
    private static final int OCTETS_PAR_LITTERAL_BINAIRE = 2000;
    private static final Pattern MINUSCULES =
            Pattern.compile("lower\\(\\(?(\\w+)\\)?(?:::text)?\\)(?: text_pattern_ops)?");
    private static final Pattern REMPLACEMENT = Pattern.compile("COALESCE\\((\\w+), '([^']*)'::(\\w+)\\)");
    private static final Pattern UUID_TEXTE =
            Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");

    private final SchemaPostgres schema;
    private final Set<String> tablesExclues;
    private final Set<String> donneesExclues;
    private final Set<String> nomsDeContraintes = new TreeSet<>();
    private final Set<String> videsObligatoires = new TreeSet<>();
    private final Set<String> defautsVides = new TreeSet<>();

    /**
     * @param tablesExclues  tables créées ailleurs (fichier portable 251)
     * @param donneesExclues tables dont les lignes ne se recopient pas : un secret tiré à la migration
     */
    RedacteurDuJournalOracle(SchemaPostgres schema, Set<String> tablesExclues, Set<String> donneesExclues) {
        this.schema = schema;
        this.tablesExclues = minuscules(tablesExclues);
        this.donneesExclues = minuscules(donneesExclues);
    }

    private static Set<String> minuscules(Set<String> noms) {
        return noms.stream().map(t -> t.toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
    }

    /** Tables portées : toutes celles du schéma, moins les exclues. */
    List<Table> tables() {
        return schema.tables().values().stream().filter(t -> !tablesExclues.contains(t.nom())).toList();
    }

    // ------------------------------------------------------------------------------------------------------- 400

    String tablesEtContraintes() {
        StringBuilder sql = new StringBuilder(entete("400", """
                Schéma métier sur Oracle Database 23ai : tables, clés primaires, unicités, contraintes et commentaires
                (US-609-i-1, ADR-0260). Rédigé par RedacteurDuJournalOracle depuis l'état final de l'historique
                PostgreSQL, relu, puis versionné; PariteDuSchemaSurOracleTest confronte chaque table aux deux SGBD.
                Une unicité PostgreSQL sur des colonnes facultatives admet plusieurs nuls : elle devient ici un index
                unique sur des expressions « case when … then colonne end », nulles hors des lignes concernées.
                Clés étrangères et index : 403, après les données (401, 402)."""));
        for (Table table : tables()) {
            sql.append("--changeset telesoin:400-").append(table.nom()).append(" dbms:oracle\n");
            if (table.commentaire() != null) {
                sql.append("--comment ").append(premiereLigne(table.commentaire())).append('\n');
            }
            sql.append(creation(table));
            sql.append(commentaires(table));
            sql.append("--rollback drop table ").append(table.nom()).append(" cascade constraints purge;\n\n");
        }
        return sql.toString();
    }

    private String creation(Table table) {
        Set<String> enCle = colonnesEnCle(table);
        List<String> lignes = new ArrayList<>();
        for (Colonne colonne : table.colonnes()) {
            String type = typeDe(colonne, enCle.contains(colonne.nom()));
            StringBuilder ligne = new StringBuilder("    ").append(colonne.nom()).append(' ').append(type);
            if (colonne.identite()) {
                ligne.append(" generated by default as identity");
            }
            if (colonne.defaut() != null) {
                String defaut = TraductionVersOracle.defaut(colonne.defaut(), type);
                if (TraductionVersOracle.VIDE.equals(defaut)) {
                    defautsVides.add(table.nom() + "." + colonne.nom() + (colonne.obligatoire() ? " not null" : ""));
                } else if (defaut != null) {
                    ligne.append(" default ").append(defaut);
                }
            }
            ligne.append(colonne.obligatoire() ? " not null" : " null");
            lignes.add(ligne.toString());
        }
        List<String> index = new ArrayList<>();
        Set<List<String>> clesPosees = new HashSet<>();
        table.clePrimaire().ifPresent(cle -> {
            lignes.add("    constraint " + nomUnique(table, cle.nom()) + " primary key (" + colonnes(cle.colonnes()) + ")");
            clesPosees.add(cle.colonnes());
        });
        for (Contrainte contrainte : table.contraintes()) {
            switch (contrainte.nature()) {
                case 'u' -> {
                    if (!clesPosees.add(contrainte.colonnes())) {
                        continue; // même clé que la clé primaire : Oracle refuse le doublon (ORA-02261)
                    }
                    List<String> facultatives = contrainte.colonnes().stream()
                            .filter(c -> !table.colonne(c).obligatoire()).toList();
                    if (facultatives.isEmpty()) {
                        lignes.add("    constraint " + nomUnique(table, contrainte.nom()) + " unique ("
                                + colonnes(contrainte.colonnes()) + ")");
                    } else {
                        index.add("create unique index " + nomUnique(table, contrainte.nom()) + " on " + table.nom()
                                + " (" + seulementSi(renseignees(facultatives), contrainte.colonnes()) + ");\n");
                    }
                }
                case 'c' -> lignes.add("    constraint " + nomUnique(table, contrainte.nom()) + " check ("
                        + TraductionVersOracle.expression(contrainte.definition()) + ")");
                default -> {
                    // clé primaire : plus haut; clés étrangères : 403
                }
            }
        }
        return "create table " + table.nom() + " (\n" + String.join(",\n", lignes) + "\n);\n" + String.join("", index);
    }

    private String typeDe(Colonne colonne, boolean enCle) {
        return TraductionVersOracle.type(colonne.type(), enCle);
    }

    /** Les noms de contrainte et d'index sont uniques par schéma sur Oracle, par table seulement sur PostgreSQL. */
    private String nomUnique(Table table, String nom) {
        if (nomsDeContraintes.add(nom)) {
            return nom;
        }
        String renomme = table.nom() + "__" + nom;
        if (!nomsDeContraintes.add(renomme)) {
            throw new IllegalStateException("Nom de contrainte en double : " + renomme);
        }
        return renomme;
    }

    private static String renseignees(List<String> colonnes) {
        return colonnes.stream().map(c -> c + " is not null").collect(Collectors.joining(" and "));
    }

    /** Une expression par colonne, nulle hors des lignes que la condition retient. */
    private static String seulementSi(String condition, List<String> expressions) {
        return expressions.stream().map(e -> "case when " + condition + " then " + e + " end")
                .collect(Collectors.joining(", "));
    }

    private static Set<String> colonnesEnCle(Table table) {
        Set<String> enCle = new HashSet<>();
        table.contraintes().stream().filter(c -> c.nature() != 'c').forEach(c -> enCle.addAll(c.colonnes()));
        for (Index index : table.index()) {
            enCle.addAll(index.colonnes());
            for (String expression : index.expressions()) {
                Matcher minuscules = MINUSCULES.matcher(expression);
                if (minuscules.matches()) {
                    enCle.add(minuscules.group(1));
                }
            }
        }
        return enCle;
    }

    private static String commentaires(Table table) {
        StringBuilder sql = new StringBuilder();
        if (table.commentaire() != null) {
            sql.append("comment on table ").append(table.nom()).append(" is ").append(texte(table.commentaire()))
                    .append(";\n");
        }
        for (Colonne colonne : table.colonnes()) {
            if (colonne.commentaire() != null) {
                sql.append("comment on column ").append(table.nom()).append('.').append(colonne.nom()).append(" is ")
                        .append(texte(colonne.commentaire())).append(";\n");
            }
        }
        return sql.toString();
    }

    // ------------------------------------------------------------------------------------------------- 401, 402

    String donnees(String numero, JdbcTemplate base, JdbcTemplate reference, String contexte, String explication) {
        StringBuilder sql = new StringBuilder(entete(numero, explication));
        for (Table table : tables()) {
            if (donneesExclues.contains(table.nom())) {
                continue;
            }
            List<List<String>> lignes = lignes(table, base);
            if (reference != null) {
                lignes.removeAll(lignesConnues(table, lignes, lignes(table, reference)));
            }
            if (lignes.isEmpty()) {
                continue;
            }
            sql.append("--changeset telesoin:").append(numero).append('-').append(table.nom()).append(" dbms:oracle");
            if (contexte != null) {
                sql.append(" contextFilter:").append(contexte);
            }
            sql.append('\n');
            String colonnes = table.colonnes().stream().map(Colonne::nom).collect(Collectors.joining(", "));
            for (int debut = 0; debut < lignes.size(); debut += LIGNES_PAR_INSERTION) {
                sql.append("insert into ").append(table.nom()).append(" (").append(colonnes).append(") values\n");
                sql.append(lignes.subList(debut, Math.min(lignes.size(), debut + LIGNES_PAR_INSERTION)).stream()
                        .map(l -> "    (" + String.join(", ", l) + ")").collect(Collectors.joining(",\n")));
                sql.append(";\n");
            }
            // Les valeurs insérées ne font pas avancer la génération : elle repart après la plus grande.
            table.colonnes().stream().filter(Colonne::identite).forEach(c -> sql.append("alter table ")
                    .append(table.nom()).append(" modify (").append(c.nom())
                    .append(" generated by default as identity (start with limit value));\n"));
            sql.append('\n');
        }
        return sql.toString();
    }

    /** Comme {@link RedacteurDuJournalSqlServer} : même clé primaire, ou même valeur d'une unicité. */
    private static List<List<String>> lignesConnues(Table table, List<List<String>> lignes,
                                                    List<List<String>> reference) {
        List<List<Integer>> cles = new ArrayList<>();
        for (Contrainte contrainte : table.contraintes()) {
            if (contrainte.nature() == 'p' || contrainte.nature() == 'u') {
                cles.add(contrainte.colonnes().stream().map(c -> table.colonnes().indexOf(table.colonne(c))).toList());
            }
        }
        if (cles.isEmpty()) {
            cles.add(IntStream.range(0, table.colonnes().size()).boxed().toList());
        }
        List<List<String>> connues = new ArrayList<>();
        for (List<String> ligne : lignes) {
            for (List<Integer> cle : cles) {
                List<String> valeur = cle.stream().map(ligne::get).toList();
                if (valeur.contains("null")) {
                    continue;
                }
                if (reference.stream().anyMatch(r -> cle.stream().map(r::get).toList().equals(valeur))) {
                    connues.add(ligne);
                    break;
                }
            }
        }
        return connues;
    }

    private List<List<String>> lignes(Table table, JdbcTemplate base) {
        String ordre = table.clePrimaire().map(c -> String.join(", ", c.colonnes())).orElse("1");
        return new ArrayList<>(base.query("select * from " + table.nom() + " order by " + ordre,
                (resultat, rang) -> ligne(table, resultat)));
    }

    private List<String> ligne(Table table, ResultSet resultat) throws SQLException {
        List<String> valeurs = new ArrayList<>();
        for (Colonne colonne : table.colonnes()) {
            valeurs.add(litteral(table, colonne, resultat));
        }
        return valeurs;
    }

    private String litteral(Table table, Colonne colonne, ResultSet resultat) throws SQLException {
        Object valeur = resultat.getObject(colonne.nom());
        if (valeur == null) {
            return "null";
        }
        String type = colonne.type();
        return switch (type) {
            case "boolean" -> Boolean.TRUE.equals(valeur) ? "true" : "false";
            case "bytea" -> binaire(resultat.getBytes(colonne.nom()));
            case "uuid" -> "hextoraw('" + valeur.toString().replace("-", "").toUpperCase(Locale.ROOT) + "')";
            case "date" -> "date '" + valeur + "'";
            case "time without time zone" -> "timestamp '1970-01-01 " + resultat.getTime(colonne.nom()).toLocalTime()
                    .format(DateTimeFormatter.ofPattern("HH:mm:ss.SSSSSS")) + "'";
            case "timestamp without time zone" -> "timestamp '" + resultat.getTimestamp(colonne.nom())
                    .toLocalDateTime().format(HORODATAGE) + "'";
            case "timestamp with time zone" -> {
                Timestamp instant = resultat.getTimestamp(colonne.nom());
                yield "timestamp '" + instant.toInstant().atOffset(ZoneOffset.UTC).toLocalDateTime().format(HORODATAGE)
                        + " +00:00'";
            }
            default -> {
                if (valeur instanceof Number nombre) {
                    yield nombre instanceof BigDecimal decimal ? decimal.toPlainString() : nombre.toString();
                }
                String texte = Objects.toString(valeur);
                if (texte.isEmpty()) {
                    if (colonne.obligatoire()) {
                        videsObligatoires.add(table.nom() + "." + colonne.nom());
                    }
                    yield "null";
                }
                yield TraductionVersOracle.type(type, false).equals("clob") ? texteLong(texte) : texte(texte);
            }
        };
    }

    private static String binaire(byte[] octets) {
        if (octets.length > OCTETS_PAR_LITTERAL_BINAIRE) {
            throw new IllegalArgumentException("Valeur binaire de " + octets.length + " octets : au-delà d'un "
                    + "littéral d'Oracle");
        }
        return "hextoraw('" + HexFormat.of().withUpperCase().formatHex(octets) + "')";
    }

    /** Un texte pour une colonne {@code clob} : par morceaux de {@value #CARACTERES_PAR_MORCEAU} caractères. */
    private static String texteLong(String valeur) {
        if (valeur.length() <= CARACTERES_PAR_MORCEAU) {
            return "to_clob(" + texte(valeur) + ")";
        }
        List<String> morceaux = new ArrayList<>();
        for (int debut = 0; debut < valeur.length(); debut += CARACTERES_PAR_MORCEAU) {
            morceaux.add("to_clob(" + texte(valeur.substring(debut, Math.min(valeur.length(),
                    debut + CARACTERES_PAR_MORCEAU))) + ")");
        }
        return String.join(" || ", morceaux);
    }

    // ------------------------------------------------------------------------------------------------------- 403

    String clesEtrangeresEtIndex() {
        StringBuilder sql = new StringBuilder(entete("403", """
                Clés étrangères et index du schéma métier sur Oracle Database 23ai (US-609-i-1, ADR-0260), posés après
                les données de référence et de démonstration (401, 402), qui les satisfont. Index d'expression de
                PostgreSQL : lower(colonne) text_pattern_ops devient un index sur lower(colonne); un index unique partiel
                devient un index unique sur des expressions « case when prédicat then colonne end »; un index ordinaire
                partiel devient un index sur ses colonnes, et un index de mêmes colonnes qu'une clé n'est pas répété
                (Oracle le refuse, ORA-01408)."""));
        for (Table table : schema.tables().values()) {
            if (tablesExclues.contains(table.nom())) {
                continue;
            }
            List<String> instructions = new ArrayList<>();
            for (Contrainte cle : table.contraintes()) {
                if (cle.nature() != 'f') {
                    continue;
                }
                instructions.add("alter table " + table.nom() + " add constraint " + nomUnique(table, cle.nom())
                        + " foreign key (" + colonnes(cle.colonnes()) + ") references " + cle.tableReferencee() + " ("
                        + colonnes(cle.colonnesReferencees()) + ")" + (cle.suppression() == 'c' ? " on delete cascade"
                        : cle.suppression() == 'n' ? " on delete set null" : "") + ";");
            }
            Set<List<String>> listesIndexees = listesDejaIndexees(table);
            for (Index index : table.index()) {
                index(table, index, listesIndexees).ifPresent(instructions::add);
            }
            if (instructions.isEmpty()) {
                continue;
            }
            sql.append("--changeset telesoin:403-").append(table.nom()).append(" dbms:oracle\n");
            instructions.forEach(i -> sql.append(i).append('\n'));
            sql.append('\n');
        }
        return sql.toString();
    }

    private static Set<List<String>> listesDejaIndexees(Table table) {
        Set<List<String>> listes = new HashSet<>();
        table.contraintes().stream().filter(c -> c.nature() == 'p' || c.nature() == 'u')
                .forEach(c -> listes.add(c.colonnes()));
        return listes;
    }

    private java.util.Optional<String> index(Table table, Index index, Set<List<String>> listesIndexees) {
        List<String> expressions = new ArrayList<>();
        for (int i = 0; i < index.expressions().size(); i++) {
            String colonne = index.colonnes().get(i);
            String expression = colonne.isEmpty() ? expressionDIndex(index, index.expressions().get(i)) : colonne;
            expressions.add(expression);
        }
        List<String> facultatives = index.colonnes().stream().filter(c -> !c.isEmpty())
                .filter(c -> !table.colonne(c).obligatoire()).toList();
        String predicat = index.predicat() == null ? null : TraductionVersOracle.expression(index.predicat());
        if (index.unique() && (predicat != null || !facultatives.isEmpty())) {
            List<String> conditions = new ArrayList<>();
            if (predicat != null) {
                conditions.add("(" + predicat + ")");
            }
            if (!facultatives.isEmpty()) {
                conditions.add(renseignees(facultatives));
            }
            return java.util.Optional.of("create unique index " + nomUnique(table, index.nom()) + " on " + table.nom()
                    + " (" + seulementSi(String.join(" and ", conditions), expressions) + ");");
        }
        List<String> ordonnees = new ArrayList<>();
        for (int i = 0; i < expressions.size(); i++) {
            ordonnees.add(expressions.get(i) + (index.descendantes().get(i) ? " desc" : ""));
        }
        if (!listesIndexees.add(ordonnees)) {
            return java.util.Optional.empty();
        }
        return java.util.Optional.of("create " + (index.unique() ? "unique " : "") + "index "
                + nomUnique(table, index.nom()) + " on " + table.nom() + " (" + String.join(", ", ordonnees) + ");");
    }

    private static String expressionDIndex(Index index, String expression) {
        Matcher minuscules = MINUSCULES.matcher(expression);
        if (minuscules.matches()) {
            return "lower(" + minuscules.group(1) + ")";
        }
        Matcher remplacement = REMPLACEMENT.matcher(expression);
        if (remplacement.matches()) {
            String valeur = remplacement.group(2);
            String litteral = remplacement.group(3).equals("uuid") && UUID_TEXTE.matcher(valeur).matches()
                    ? "hextoraw('" + valeur.replace("-", "").toUpperCase(Locale.ROOT) + "')" : "'" + valeur + "'";
            return "coalesce(" + remplacement.group(1) + ", " + litteral + ")";
        }
        throw new IllegalArgumentException("Index d'expression non traduit : " + index.nom() + " " + expression);
    }

    /**
     * Ce que la chaîne vide d'Oracle change à ce schéma (ADR-0260) : valeurs par défaut vides, non écrites, et
     * données vides de colonnes obligatoires, que l'insertion refusera — relevées pour l'inventaire 21.
     */
    String releveDesChainesVides() {
        return "Valeurs par défaut vides (non écrites) : " + defautsVides + "\nDonnées vides de colonnes obligatoires : "
                + videsObligatoires + "\n";
    }

    // ---------------------------------------------------------------------------------------------------- outils

    private static String entete(String numero, String explication) {
        String ligne = "-- " + "-".repeat(117) + "\n";
        return "--liquibase formatted sql\n\n" + ligne + "-- " + numero + " — "
                + explication.lines().collect(Collectors.joining("\n--   ")) + "\n" + ligne + "\n";
    }

    private static String premiereLigne(String texte) {
        String ligne = texte.lines().findFirst().orElse("").trim();
        return ligne.length() > 200 ? ligne.substring(0, 197) + "..." : ligne;
    }

    private static String colonnes(List<String> colonnes) {
        return String.join(", ", colonnes);
    }

    /** Littéral de texte; au-delà de 4000 octets, Oracle le refuse (ORA-01704) : le rédacteur aussi. */
    static String texte(String valeur) {
        if (valeur.getBytes(StandardCharsets.UTF_8).length > 4000) {
            throw new IllegalArgumentException("Texte de plus de 4000 octets : " + valeur.substring(0, 60) + "…");
        }
        return "'" + valeur.replace("'", "''") + "'";
    }
}
