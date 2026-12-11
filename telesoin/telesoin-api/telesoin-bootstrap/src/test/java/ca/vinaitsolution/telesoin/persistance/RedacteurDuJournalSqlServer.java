package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.persistance.SchemaPostgres.Colonne;
import ca.vinaitsolution.telesoin.persistance.SchemaPostgres.Contrainte;
import ca.vinaitsolution.telesoin.persistance.SchemaPostgres.Index;
import ca.vinaitsolution.telesoin.persistance.SchemaPostgres.Table;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Rédige le schéma métier de SQL Server à partir du schéma que l'historique PostgreSQL laisse (US-609-g, ADR-0228).
 *
 * <p>L'historique PostgreSQL (001 à 271) décrit l'évolution d'une base qui existe; une base SQL Server part de son
 * état final (ADR-0213). Ce rédacteur lit cet état au catalogue d'une base PostgreSQL migrée et en écrit quatre
 * fichiers Liquibase, relus puis versionnés :
 * <ul>
 *   <li>300 — tables, clés primaires, unicités, contraintes {@code check}, valeurs par défaut, descriptions;</li>
 *   <li>301 — données de référence (ce que l'historique insère hors du contexte {@code demo});</li>
 *   <li>302 — cohorte de démonstration (contexte {@code demo});</li>
 *   <li>303 — clés étrangères et index, posés après les données.</li>
 * </ul>
 * Les tables déjà créées par les lots précédents (251, 275 à 293) sont laissées à leurs fichiers. Les mécanismes
 * procéduraux (inaltérabilité, historisation, vues analytiques) ne se dérivent pas d'un catalogue : ils sont écrits à
 * la main, 304 et suivantes. {@code PariteDuSchemaSurLesDeuxSgbdTest} vérifie à chaque passe que le journal SQL Server
 * suit l'historique PostgreSQL.
 */
final class RedacteurDuJournalSqlServer {

    private static final DateTimeFormatter HORODATAGE = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSSSS");
    private static final int LIGNES_PAR_INSERTION = 500;

    private final SchemaPostgres schema;
    private final Set<String> tablesExclues;
    private final Set<String> colonnesAscii;

    RedacteurDuJournalSqlServer(SchemaPostgres schema, Set<String> tablesExclues) {
        this.schema = schema;
        this.tablesExclues = tablesExclues.stream().map(t -> t.toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
        this.colonnesAscii = colonnesDeCodeDEtablissement(schema);
    }

    /** Tables portées par ce lot : toutes celles du schéma, moins celles des lots précédents. */
    List<Table> tables() {
        return schema.tables().values().stream().filter(t -> !tablesExclues.contains(t.nom())).toList();
    }

    /**
     * Le code d'établissement, et toute colonne qui le référence de proche en proche, s'écrivent en {@code varchar} :
     * c'est le type du paramètre des prédicats de la Security Policy (270) et des tables des lots b à f, et une clé
     * étrangère de SQL Server exige le même type des deux côtés.
     */
    private static Set<String> colonnesDeCodeDEtablissement(SchemaPostgres schema) {
        Set<String> ascii = new HashSet<>();
        ascii.add("etablissement.code");
        schema.tables().values().forEach(t -> t.colonnes().stream().filter(c -> c.nom().equals("etablissement"))
                .forEach(c -> ascii.add(t.nom() + ".etablissement")));
        boolean change = true;
        while (change) {
            change = false;
            for (Table table : schema.tables().values()) {
                for (Contrainte cle : table.contraintes()) {
                    if (cle.nature() != 'f') {
                        continue;
                    }
                    for (int i = 0; i < cle.colonnes().size(); i++) {
                        String locale = table.nom() + "." + cle.colonnes().get(i);
                        String distante = cle.tableReferencee() + "." + cle.colonnesReferencees().get(i);
                        if (ascii.contains(locale) != ascii.contains(distante)) {
                            ascii.add(locale);
                            ascii.add(distante);
                            change = true;
                        }
                    }
                }
            }
        }
        return ascii;
    }

    // ------------------------------------------------------------------------------------------------------- 300

    String tablesEtContraintes() {
        StringBuilder sql = new StringBuilder(entete("300", """
                Schéma métier sur SQL Server : tables, clés primaires, unicités, contraintes et descriptions
                (US-609-g, ADR-0228). Rédigé par RedacteurDuJournalSqlServer depuis l'état final de l'historique
                PostgreSQL (001 à 271), relu, puis versionné; PariteDuSchemaSurLesDeuxSgbdTest confronte chaque table
                aux deux SGBD. Une unicité PostgreSQL sur des colonnes facultatives admet plusieurs nuls : elle devient
                ici un index unique filtré sur les lignes dont toutes ces colonnes sont renseignées, la même règle.
                Clés étrangères et index : 303, après les données (301, 302)."""));
        for (Table table : tables()) {
            sql.append("--changeset telesoin:300-").append(table.nom()).append(" dbms:mssql splitStatements:false\n");
            if (table.commentaire() != null) {
                sql.append("--comment ").append(premiereLigne(table.commentaire())).append('\n');
            }
            sql.append(creation(table));
            sql.append(descriptions(table));
            sql.append("--rollback drop table ").append(nom(table.nom())).append(";\n\n");
        }
        return sql.toString();
    }

    private String creation(Table table) {
        Set<String> enCle = colonnesEnCle(table);
        Set<String> booleens = colonnesBooleennes(table);
        List<String> lignes = new ArrayList<>();
        for (Colonne colonne : table.colonnes()) {
            StringBuilder ligne = new StringBuilder("    ").append(nom(colonne.nom())).append(' ')
                    .append(typeDe(table, colonne, enCle.contains(colonne.nom())));
            if (colonne.identite()) {
                ligne.append(" identity(1,1)");
            }
            ligne.append(colonne.obligatoire() ? " not null" : " null");
            if (colonne.defaut() != null) {
                ligne.append(" constraint ").append(nom("df_" + table.nom() + "_" + colonne.nom()))
                        .append(" default ").append(TraductionVersSqlServer.defaut(colonne.defaut()));
            }
            lignes.add(ligne.toString());
        }
        List<String> filtres = new ArrayList<>();
        for (Contrainte contrainte : table.contraintes()) {
            switch (contrainte.nature()) {
                case 'p' -> lignes.add("    constraint " + nom(contrainte.nom()) + " primary key ("
                        + colonnes(contrainte.colonnes()) + ")");
                case 'u' -> {
                    List<String> facultatives = contrainte.colonnes().stream()
                            .filter(c -> !table.colonne(c).obligatoire()).toList();
                    if (facultatives.isEmpty()) {
                        lignes.add("    constraint " + nom(contrainte.nom()) + " unique ("
                                + colonnes(contrainte.colonnes()) + ")");
                    } else {
                        filtres.add("create unique index " + nom(contrainte.nom()) + " on " + nom(table.nom()) + " ("
                                + colonnes(contrainte.colonnes()) + ") where "
                                + facultatives.stream().map(c -> nom(c) + " is not null")
                                .collect(Collectors.joining(" and ")) + ";\n");
                    }
                }
                case 'c' -> lignes.add("    constraint " + nom(contrainte.nom()) + " check ("
                        + TraductionVersSqlServer.expression(contrainte.definition(), booleens) + ")");
                default -> {
                    // clés étrangères : 303
                }
            }
        }
        return "create table " + nom(table.nom()) + " (\n" + String.join(",\n", lignes) + "\n);\n"
                + String.join("", filtres);
    }

    private String typeDe(Table table, Colonne colonne, boolean enCle) {
        return TraductionVersSqlServer.type(colonne.type(), colonnesAscii.contains(table.nom() + "." + colonne.nom()),
                enCle);
    }

    private static Set<String> colonnesEnCle(Table table) {
        Set<String> enCle = new HashSet<>();
        table.contraintes().stream().filter(c -> c.nature() != 'c').forEach(c -> enCle.addAll(c.colonnes()));
        table.index().forEach(i -> enCle.addAll(i.colonnes()));
        return enCle;
    }

    private static Set<String> colonnesBooleennes(Table table) {
        return table.colonnes().stream().filter(c -> c.type().equals("boolean")).map(Colonne::nom)
                .collect(Collectors.toSet());
    }

    private static String descriptions(Table table) {
        StringBuilder sql = new StringBuilder();
        if (table.commentaire() != null) {
            sql.append("exec sys.sp_addextendedproperty N'MS_Description', ").append(texte(table.commentaire()))
                    .append(", N'SCHEMA', N'dbo', N'TABLE', N'").append(table.nom()).append("';\n");
        }
        for (Colonne colonne : table.colonnes()) {
            if (colonne.commentaire() != null) {
                sql.append("exec sys.sp_addextendedproperty N'MS_Description', ").append(texte(colonne.commentaire()))
                        .append(", N'SCHEMA', N'dbo', N'TABLE', N'").append(table.nom())
                        .append("', N'COLUMN', N'").append(colonne.nom()).append("';\n");
            }
        }
        return sql.toString();
    }

    // ------------------------------------------------------------------------------------------------- 301, 302

    String donnees(String numero, JdbcTemplate base, JdbcTemplate reference, String contexte, String explication) {
        StringBuilder sql = new StringBuilder(entete(numero, explication));
        for (Table table : tables()) {
            List<List<String>> lignes = lignes(table, base);
            if (reference != null) {
                lignes.removeAll(lignesConnues(table, lignes, lignes(table, reference)));
            }
            if (lignes.isEmpty()) {
                continue;
            }
            sql.append("--changeset telesoin:").append(numero).append('-').append(table.nom())
                    .append(" dbms:mssql splitStatements:false");
            if (contexte != null) {
                sql.append(" contextFilter:").append(contexte);
            }
            sql.append('\n');
            boolean identite = table.colonnes().stream().anyMatch(Colonne::identite);
            if (identite) {
                sql.append("set identity_insert ").append(nom(table.nom())).append(" on;\n");
            }
            String colonnes = table.colonnes().stream().map(c -> nom(c.nom())).collect(Collectors.joining(", "));
            for (int debut = 0; debut < lignes.size(); debut += LIGNES_PAR_INSERTION) {
                sql.append("insert into ").append(nom(table.nom())).append(" (").append(colonnes).append(") values\n");
                sql.append(lignes.subList(debut, Math.min(lignes.size(), debut + LIGNES_PAR_INSERTION)).stream()
                        .map(l -> "    (" + String.join(", ", l) + ")").collect(Collectors.joining(",\n")));
                sql.append(";\n");
            }
            if (identite) {
                sql.append("set identity_insert ").append(nom(table.nom())).append(" off;\n");
            }
            sql.append('\n');
        }
        return sql.toString();
    }

    /**
     * Lignes de la cohorte de démonstration déjà présentes dans les données de référence : même clé primaire, ou même
     * valeur d'une unicité. Un référentiel tiré au hasard ({@code gen_random_uuid()}) n'a pas la même clé d'une base à
     * l'autre, mais la même unicité métier.
     */
    private static List<List<String>> lignesConnues(Table table, List<List<String>> lignes,
                                                    List<List<String>> reference) {
        List<List<Integer>> cles = new ArrayList<>();
        for (Contrainte contrainte : table.contraintes()) {
            if (contrainte.nature() == 'p' || contrainte.nature() == 'u') {
                cles.add(contrainte.colonnes().stream().map(c -> table.colonnes().indexOf(table.colonne(c))).toList());
            }
        }
        if (cles.isEmpty()) {
            cles.add(java.util.stream.IntStream.range(0, table.colonnes().size()).boxed().toList());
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

    private static List<List<String>> lignes(Table table, JdbcTemplate base) {
        String ordre = table.clePrimaire().map(c -> String.join(", ", c.colonnes())).orElse("1");
        return new ArrayList<>(base.query("select * from " + table.nom() + " order by " + ordre,
                (resultat, rang) -> ligne(table, resultat)));
    }

    private static List<String> ligne(Table table, ResultSet resultat) throws SQLException {
        List<String> valeurs = new ArrayList<>();
        for (Colonne colonne : table.colonnes()) {
            valeurs.add(litteral(colonne, resultat));
        }
        return valeurs;
    }

    private static String litteral(Colonne colonne, ResultSet resultat) throws SQLException {
        Object valeur = resultat.getObject(colonne.nom());
        if (valeur == null) {
            return "null";
        }
        String type = colonne.type();
        if (type.equals("boolean")) {
            return Boolean.TRUE.equals(valeur) ? "1" : "0";
        }
        if (type.equals("bytea")) {
            return "0x" + HexFormat.of().formatHex(resultat.getBytes(colonne.nom()));
        }
        if (type.equals("timestamp without time zone")) {
            return "'" + resultat.getTimestamp(colonne.nom()).toLocalDateTime().format(HORODATAGE) + "'";
        }
        if (type.equals("timestamp with time zone")) {
            Timestamp instant = resultat.getTimestamp(colonne.nom());
            return "'" + instant.toInstant().atOffset(java.time.ZoneOffset.UTC).toLocalDateTime().format(HORODATAGE)
                    + "+00:00'";
        }
        if (valeur instanceof Number nombre) {
            return nombre instanceof BigDecimal decimal ? decimal.toPlainString() : nombre.toString();
        }
        if (type.equals("uuid") || type.equals("date") || type.startsWith("time")) {
            return "'" + valeur + "'";
        }
        return texte(Objects.toString(valeur));
    }

    // ------------------------------------------------------------------------------------------------------- 303

    String clesEtrangeresEtIndex() {
        StringBuilder sql = new StringBuilder(entete("303", """
                Clés étrangères et index du schéma métier sur SQL Server (US-609-g, ADR-0228), posés après les données
                de référence et de démonstration (301, 302), qui les satisfont. Index d'expression de PostgreSQL :
                lower(colonne) text_pattern_ops devient un index sur la colonne (recherche par préfixe; la casse est
                ramenée par la requête); une unicité sur coalesce(colonne, valeur) devient deux index uniques filtrés,
                colonne renseignée ou non — la même règle."""));
        Set<String> nomsPris = new TreeSet<>();
        for (Table table : schema.tables().values()) {
            boolean portee = !tablesExclues.contains(table.nom());
            if (!portee && table.nom().equals("spring_session_attributes")) {
                continue; // clé de la bibliothèque, déjà posée par la 275
            }
            List<String> instructions = new ArrayList<>();
            for (Contrainte cle : table.contraintes()) {
                if (cle.nature() != 'f') {
                    continue;
                }
                String nom = cle.nom();
                if (!nomsPris.add(nom)) {
                    nom = (table.nom() + "__" + cle.nom());
                    nomsPris.add(nom);
                }
                instructions.add("alter table " + nom(table.nom()) + " add constraint " + nom(nom) + " foreign key ("
                        + colonnes(cle.colonnes()) + ") references " + nom(cle.tableReferencee()) + " ("
                        + colonnes(cle.colonnesReferencees()) + ")" + (cle.suppression() == 'c' ? " on delete cascade"
                        : cle.suppression() == 'n' ? " on delete set null" : "") + ";");
            }
            if (portee) {
                for (Index index : table.index()) {
                    instructions.addAll(index(table, index));
                }
            }
            if (instructions.isEmpty()) {
                continue;
            }
            sql.append("--changeset telesoin:303-").append(table.nom()).append(" dbms:mssql splitStatements:false\n");
            instructions.forEach(i -> sql.append(i).append('\n'));
            sql.append('\n');
        }
        return sql.toString();
    }

    private List<String> index(Table table, Index index) {
        List<String> colonnes = new ArrayList<>();
        String coalesce = null;
        for (int i = 0; i < index.expressions().size(); i++) {
            String expression = index.expressions().get(i);
            String colonne = index.colonnes().get(i);
            if (colonne.isEmpty()) {
                java.util.regex.Matcher minuscules =
                        java.util.regex.Pattern.compile("lower\\(\\(?(\\w+)\\)?(?:::text)?\\)(?: text_pattern_ops)?")
                                .matcher(expression);
                java.util.regex.Matcher remplacement =
                        java.util.regex.Pattern.compile("COALESCE\\((\\w+), .*\\)").matcher(expression);
                if (minuscules.matches()) {
                    colonne = minuscules.group(1);
                } else if (remplacement.matches()) {
                    colonne = remplacement.group(1);
                    coalesce = colonne;
                } else {
                    throw new IllegalArgumentException("Index d'expression non traduit : " + index.nom() + " "
                            + expression);
                }
            }
            colonnes.add(nom(colonne) + (index.descendantes().get(i) ? " desc" : ""));
        }
        String predicat = index.predicat() == null ? null
                : TraductionVersSqlServer.expression(index.predicat(), colonnesBooleennes(table));
        String debut = "create " + (index.unique() ? "unique " : "") + "index ";
        if (coalesce != null) {
            String colonneRemplacee = nom(coalesce);
            String renseignee = nom(coalesce) + " is not null";
            String absente = nom(coalesce) + " is null";
            List<String> sansLaColonne = colonnes.stream().filter(c -> !c.equals(colonneRemplacee)).toList();
            return List.of(
                    debut + nom(index.nom()) + " on " + nom(table.nom()) + " (" + String.join(", ", colonnes)
                            + ") where " + renseignee + ";",
                    debut + nom(index.nom() + "_sans_" + coalesce) + " on " + nom(table.nom()) + " ("
                            + String.join(", ", sansLaColonne) + ") where " + absente + ";");
        }
        return List.of(debut + nom(index.nom()) + " on " + nom(table.nom()) + " (" + String.join(", ", colonnes) + ")"
                + (predicat == null ? "" : " where " + predicat) + ";");
    }

    // ------------------------------------------------------------------------------------------------------- 307

    /** Descriptions des vues analytiques et de leurs colonnes, que le constructeur et le flux lisent au dictionnaire. */
    static String descriptionsDesVues(List<SchemaPostgres.Description> descriptions) {
        StringBuilder sql = new StringBuilder(entete("307", """
                Descriptions des vues analytiques sur SQL Server (critère 11.3; ADR-0098, ADR-0222, ADR-0228) : les
                commentaires des vues de PostgreSQL (120, 139, 266), en MS_Description, que le dictionnaire du
                dialecte lit pour le constructeur de requêtes, les tableaux de bord et le flux OData."""));
        java.util.Map<String, List<SchemaPostgres.Description>> parVue = new java.util.TreeMap<>();
        descriptions.forEach(d -> parVue.computeIfAbsent(d.vue(), v -> new ArrayList<>()).add(d));
        parVue.forEach((vue, lignes) -> {
            sql.append("--changeset telesoin:307-").append(vue.replace('_', '-'))
                    .append("-descriptions dbms:mssql splitStatements:false\n");
            for (SchemaPostgres.Description d : lignes) {
                sql.append("exec sys.sp_addextendedproperty N'MS_Description', ").append(texte(d.texte()))
                        .append(", N'SCHEMA', N'analytique', N'VIEW', N'").append(vue).append("'");
                if (d.colonne() != null) {
                    sql.append(", N'COLUMN', N'").append(d.colonne()).append("'");
                }
                sql.append(";\n");
            }
            sql.append('\n');
        });
        return sql.toString();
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
        return colonnes.stream().map(RedacteurDuJournalSqlServer::nom).collect(Collectors.joining(", "));
    }

    private static String nom(String identifiant) {
        return TraductionVersSqlServer.identifiant(identifiant);
    }

    static String texte(String valeur) {
        return "N'" + valeur.replace("'", "''") + "'";
    }

    /** Tables nommées dans les migrations SQL Server existantes : elles appartiennent aux lots précédents. */
    static Set<String> tablesDesLotsPrecedents(String migrationsSqlServer) {
        Map<String, String> tables = new LinkedHashMap<>();
        java.util.regex.Matcher creation = java.util.regex.Pattern
                .compile("(?i)create\\s+table\\s+(?:\\[?(\\w+)]?\\.)?\\[?(\\w+)").matcher(migrationsSqlServer);
        while (creation.find()) {
            if (creation.group(1) == null || "dbo".equalsIgnoreCase(creation.group(1))) {
                tables.put(creation.group(2).toLowerCase(Locale.ROOT), creation.group(2));
            }
        }
        tables.put("compteur_de_debit", "compteur_de_debit");
        return tables.keySet();
    }
}
