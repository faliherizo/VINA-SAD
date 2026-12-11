package ca.vinaitsolution.telesoin.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * US-609-f et g (ADR-0227, ADR-0228) — les migrations procédurales de PostgreSQL ont leur pendant sur SQL Server.
 *
 * <p>Le lot f a porté le mécanisme (inaltérabilité, pseudonyme, comptes de lecture), le lot g le schéma métier entier.
 * Le plan d'attente du lot f s'est vidé : chaque vue analytique est portée, et toute table que PostgreSQL protège —
 * ajout seul, garde à condition, historisation, refus de la troncature — reçoit sur SQL Server une protection de même
 * portée dès qu'elle y est créée. Une table ajoutée plus tard d'un seul côté fait échouer ces règles.
 */
@DisplayName("Migrations procédurales portées sur SQL Server à mesure que leurs tables y arrivent (US-609-f, g)")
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
    /** Gardes à condition (clôture unique, fige) et historisation : tout déclencheur de ligne hors ajout seul. */
    private static final Pattern GARDE_POSTGRES = Pattern.compile("create\\s+trigger\\s+(?!\\w+_ajout_seul\\s)\\w+\\s+"
            + "(?:before|after)\\s+(?:insert\\s+or\\s+)?update\\s+or\\s+delete\\s+on\\s+(\\w+)");
    private static final Pattern TRONCATURE_POSTGRES =
            Pattern.compile("create\\s+trigger\\s+\\w+\\s+before\\s+truncate\\s+on\\s+(\\w+)");
    /** Boucle PostgreSQL qui pose ses déclencheurs par format() sur une liste de tables (224, échanges). */
    private static final Pattern BOUCLE_POSTGRES = Pattern.compile("foreach\\s+\\w+\\s+in\\s+array\\s+array\\[([^]]*)]\\s+loop"
            + "(.*?)end\\s+loop", Pattern.DOTALL);
    private static final Pattern NOM_ENTRE_APOSTROPHES = Pattern.compile("'(\\w+)'");
    private static final Pattern RATTACHEMENT_DES_COMPTES =
            Pattern.compile("alter\\s+table\\s+(?:\\[?dbo]?\\.)?\\[?acces_analytique]?\\s+add\\s+[^;]*references\\s+"
                    + "(?:\\[?dbo]?\\.)?\\[?etablissement\\b");
    private static final Pattern AJOUT_SEUL_SQL_SERVER =
            Pattern.compile("mettre_en_ajout_seul\\s+n'dbo',\\s*n'(\\w+)'");
    private static final Pattern CLOTURE_UNIQUE_SQL_SERVER =
            Pattern.compile("mettre_en_cloture_unique\\s+n'dbo',\\s*n'(\\w+)'");
    /** Déclencheur écrit à la main (305) : garde à condition ou historisation, sur une table de dbo. */
    private static final Pattern DECLENCHEUR_SQL_SERVER = Pattern.compile("create\\s+trigger\\s+dbo\\.\\w+\\s+on\\s+dbo\\.(\\w+)\\s+"
            + "after\\s+(?:insert,\\s*)?update,\\s*delete");
    private static final Pattern TRONCATURE_SQL_SERVER =
            Pattern.compile("interdire_la_troncature\\s+n'dbo',\\s*n'(\\w+)'");

    @Test
    @DisplayName("chaque vue analytique de PostgreSQL est portée sur SQL Server, et aucune autre n'y est créée")
    void vuesAnalytiques() {
        Set<String> vuesPostgres = captures(lire(POSTGRES), VUE_POSTGRES, 1);

        assertThat(vuesPostgres).contains("demandes", "heures_autorisees");
        assertThat(captures(lire(SQL_SERVER), VUE_SQL_SERVER, 1)).isEqualTo(vuesPostgres);
    }

    @Test
    @DisplayName("une table en ajout seul sur PostgreSQL l'est aussi sur SQL Server dès qu'elle y est créée")
    void tablesEnAjoutSeul() {
        String postgres = lire(POSTGRES);
        Set<String> enAjoutSeulSurPostgres = captures(postgres, AJOUT_SEUL_POSTGRES, 1);
        enAjoutSeulSurPostgres.addAll(tablesDesBoucles(postgres, "before update or delete"));
        String sqlServer = lire(SQL_SERVER);
        Set<String> enAjoutSeulSurSqlServer = captures(sqlServer, AJOUT_SEUL_SQL_SERVER, 1);
        Set<String> protegees = new TreeSet<>(enAjoutSeulSurSqlServer);
        // tentative_sur_compte_inconnu : ajout seul pendant treize mois, puis épurable — un déclencheur écrit à la main.
        protegees.addAll(captures(sqlServer, DECLENCHEUR_SQL_SERVER, 1));

        Set<String> attendues = creeesSurSqlServer(enAjoutSeulSurPostgres, sqlServer);
        assertThat(attendues).contains("registre_des_cles", "signal_d_alerte", "service_rendu", "tentative_sur_compte_inconnu");
        assertThat(protegees).as("tables créées sur SQL Server sans leur refus d'altération").containsAll(attendues);
        assertThat(enAjoutSeulSurPostgres).as("ajout seul sur SQL Server sans équivalent sur PostgreSQL")
                .containsAll(enAjoutSeulSurSqlServer);
    }

    @Test
    @DisplayName("une garde à condition ou une historisation de PostgreSQL a son déclencheur sur SQL Server")
    void gardesAConditionEtHistorisation() {
        String sqlServer = lire(SQL_SERVER);
        Set<String> attendues = creeesSurSqlServer(captures(lire(POSTGRES), GARDE_POSTGRES, 1), sqlServer);
        Set<String> gardees = captures(sqlServer, CLOTURE_UNIQUE_SQL_SERVER, 1);
        gardees.addAll(captures(sqlServer, DECLENCHEUR_SQL_SERVER, 1));

        assertThat(attendues).contains("mandat_partenaire", "note_brouillon", "rattachement_usager");
        assertThat(gardees).as("gardes à condition de PostgreSQL absentes de SQL Server").containsAll(attendues);
    }

    @Test
    @DisplayName("une table que PostgreSQL protège de la troncature l'est aussi sur SQL Server")
    void troncatureRefusee() {
        String sqlServer = lire(SQL_SERVER);
        String postgres = lire(POSTGRES);
        Set<String> tronquablesSurPostgres = captures(postgres, TRONCATURE_POSTGRES, 1);
        tronquablesSurPostgres.addAll(tablesDesBoucles(postgres, "before truncate"));
        Set<String> attendues = creeesSurSqlServer(tronquablesSurPostgres, sqlServer);
        // mettre_en_ajout_seul et mettre_en_cloture_unique posent le refus de la troncature eux-mêmes.
        Set<String> refusees = captures(sqlServer, TRONCATURE_SQL_SERVER, 1);
        refusees.addAll(captures(sqlServer, AJOUT_SEUL_SQL_SERVER, 1));
        refusees.addAll(captures(sqlServer, CLOTURE_UNIQUE_SQL_SERVER, 1));

        assertThat(attendues).hasSizeGreaterThan(100);
        assertThat(refusees).as("tables tronquables sur SQL Server, non sur PostgreSQL").containsAll(attendues);
    }

    /** Tables d'une boucle PostgreSQL dont le corps pose un déclencheur de ce geste. */
    private static Set<String> tablesDesBoucles(String postgres, String geste) {
        return BOUCLE_POSTGRES.matcher(postgres).results()
                .filter(boucle -> boucle.group(2).contains("create trigger %i " + geste))
                .flatMap(boucle -> NOM_ENTRE_APOSTROPHES.matcher(boucle.group(1)).results().map(nom -> nom.group(1)))
                .collect(Collectors.toCollection(TreeSet::new));
    }

    private static Set<String> creeesSurSqlServer(Set<String> tables, String sqlServer) {
        Set<String> creees = tablesDbo(sqlServer);
        return tables.stream().filter(creees::contains).collect(Collectors.toCollection(TreeSet::new));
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
