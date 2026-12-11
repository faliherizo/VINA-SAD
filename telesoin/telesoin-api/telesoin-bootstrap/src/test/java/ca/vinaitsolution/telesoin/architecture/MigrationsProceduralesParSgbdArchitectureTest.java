package ca.vinaitsolution.telesoin.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * US-609-f (ADR-0227) — plan exécutable des migrations procédurales qui restent à porter sur SQL Server.
 *
 * <p>Le lot f a porté le mécanisme (inaltérabilité, pseudonyme, comptes de lecture) et les tables dont les sources
 * existent déjà sur SQL Server. Le reste attend les tables métier du lot g. Ce plan dit lesquelles, et cesse de tenir
 * dès qu'elles arrivent : une vue dont toutes les sources existent sur SQL Server doit y être portée, et une table créée
 * sur SQL Server alors que PostgreSQL la garde en ajout seul doit y recevoir le même refus. Le lot g ne peut donc pas
 * créer une table du journal ou une source analytique sans porter aussi ce qui la protège.
 */
@DisplayName("Migrations procédurales portées sur SQL Server à mesure que leurs tables y arrivent (US-609-f, ADR-0227)")
class MigrationsProceduralesParSgbdArchitectureTest {

    private static final Path POSTGRES = Path.of("src", "main", "resources", "db", "changelog");
    private static final Path SQL_SERVER = Path.of("src", "main", "resources", "db", "sqlserver");

    private static final Pattern VUE_POSTGRES =
            Pattern.compile("create\\s+(?:or\\s+replace\\s+)?view\\s+analytique\\.(\\w+)");
    private static final Pattern VUE_SQL_SERVER =
            Pattern.compile("create\\s+(?:or\\s+alter\\s+)?view\\s+\\[?analytique]?\\.\\[?(\\w+)");
    private static final Pattern TABLE_SQL_SERVER =
            Pattern.compile("create\\s+table\\s+(?:\\[?(\\w+)]?\\.)?\\[?(\\w+)");
    private static final Pattern AJOUT_SEUL_POSTGRES =
            Pattern.compile("create\\s+trigger\\s+\\w+_ajout_seul\\s+before\\s+update\\s+or\\s+delete\\s+on\\s+(\\w+)");
    private static final Pattern RATTACHEMENT_DES_COMPTES =
            Pattern.compile("alter\\s+table\\s+(?:\\[?dbo]?\\.)?\\[?acces_analytique]?\\s+add\\s+[^;]*references\\s+"
                    + "(?:\\[?dbo]?\\.)?\\[?etablissement\\b");
    private static final Pattern AJOUT_SEUL_SQL_SERVER =
            Pattern.compile("mettre_en_ajout_seul\\s+n'dbo',\\s*n'(\\w+)'");

    /**
     * Vue analytique de PostgreSQL non encore portée → tables sources qui manquent à SQL Server. {@code libelle()}
     * lit {@code libelle_referentiel}; les autres tables sont celles de chaque {@code from} et {@code join}.
     */
    private static final Map<String, Set<String>> VUES_EN_ATTENTE_DE_LEURS_SOURCES = Map.of(
            "demandes", Set.of("demande_service", "libelle_referentiel"),
            "occurrences", Set.of("occurrence_intervention", "intervention_planifiee", "libelle_referentiel"),
            "services_rendus", Set.of("service_rendu_version", "service_rendu", "decision_correction_service",
                    "libelle_referentiel"),
            "plans", Set.of("plan_intervention_version", "plan_intervention", "plan_intervention_element",
                    "plan_intervention_responsable", "libelle_referentiel"),
            "evaluations", Set.of("evaluation_rsipa"),
            "notes", Set.of("note_intervention", "note_intervention_addenda", "libelle_referentiel"),
            "orientations", Set.of("demande_orientation", "demande_orientation_commentaire"),
            "mandats", Set.of("mandat_partenaire", "partenaire_version", "libelle_referentiel"),
            "heures_autorisees", Set.of("heures_autorisees", "libelle_referentiel"));

    @Test
    @DisplayName("chaque vue analytique est portée, ou attend une source qui manque encore à SQL Server")
    void vuesAnalytiques() {
        Set<String> vuesPostgres = captures(lire(POSTGRES), VUE_POSTGRES, 1);
        Set<String> vuesSqlServer = captures(lire(SQL_SERVER), VUE_SQL_SERVER, 1);
        Set<String> tablesSqlServer = tablesDbo(lire(SQL_SERVER));

        assertThat(VUES_EN_ATTENTE_DE_LEURS_SOURCES.keySet())
                .as("le plan ne nomme que des vues de PostgreSQL non portées")
                .allMatch(vuesPostgres::contains)
                .noneMatch(vuesSqlServer::contains);
        assertThat(vuesPostgres)
                .as("vue de PostgreSQL ni portée ni au plan")
                .allMatch(vue -> vuesSqlServer.contains(vue) || VUES_EN_ATTENTE_DE_LEURS_SOURCES.containsKey(vue));
        assertThat(VUES_EN_ATTENTE_DE_LEURS_SOURCES)
                .as("vue au plan dont toutes les sources existent sur SQL Server : à porter maintenant")
                .allSatisfy((vue, sources) -> assertThat(tablesSqlServer).doesNotContainAnyElementsOf(sources));
    }

    @Test
    @DisplayName("une table en ajout seul sur PostgreSQL l'est aussi sur SQL Server dès qu'elle y est créée")
    void tablesEnAjoutSeul() {
        Set<String> enAjoutSeulSurPostgres = captures(lire(POSTGRES), AJOUT_SEUL_POSTGRES, 1);
        String sqlServer = lire(SQL_SERVER);
        Set<String> creeesSurSqlServer = tablesDbo(sqlServer);
        Set<String> enAjoutSeulSurSqlServer = captures(sqlServer, AJOUT_SEUL_SQL_SERVER, 1);

        Set<String> attendues = enAjoutSeulSurPostgres.stream()
                .filter(creeesSurSqlServer::contains).collect(Collectors.toCollection(TreeSet::new));
        assertThat(attendues).contains("registre_des_cles", "signal_d_alerte");
        assertThat(enAjoutSeulSurSqlServer).as("tables créées sur SQL Server sans leur refus d'altération")
                .containsAll(attendues);
        assertThat(enAjoutSeulSurPostgres).as("ajout seul sur SQL Server sans équivalent sur PostgreSQL")
                .containsAll(enAjoutSeulSurSqlServer);
    }

    @Test
    @DisplayName("les comptes de lecture se rattachent à un établissement existant dès que la table en est créée")
    void rattachementDesComptesDeLecture() {
        String sqlServer = lire(SQL_SERVER);
        boolean rattache = RATTACHEMENT_DES_COMPTES.matcher(sqlServer).find();

        assertThat(rattache).as("clé étrangère de acces_analytique vers etablissement (ADR-0227, lot g)")
                .isEqualTo(tablesDbo(sqlServer).contains("etablissement"));
    }

    private static Set<String> tablesDbo(String migrations) {
        Matcher m = TABLE_SQL_SERVER.matcher(migrations);
        Set<String> tables = new TreeSet<>();
        while (m.find()) {
            if (m.group(1) == null || "dbo".equals(m.group(1))) {
                tables.add(m.group(2));
            }
        }
        return tables;
    }

    private static Set<String> captures(String texte, Pattern motif, int groupe) {
        return motif.matcher(texte).results().map(r -> r.group(groupe)).collect(Collectors.toCollection(TreeSet::new));
    }

    private static String lire(Path dossier) {
        try (Stream<Path> fichiers = Files.list(dossier)) {
            return fichiers.filter(f -> f.toString().endsWith(".sql")).sorted()
                    .map(MigrationsProceduralesParSgbdArchitectureTest::contenu)
                    .collect(Collectors.joining("\n")).toLowerCase(Locale.ROOT);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String contenu(Path fichier) {
        try {
            return Files.readString(fichier);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
