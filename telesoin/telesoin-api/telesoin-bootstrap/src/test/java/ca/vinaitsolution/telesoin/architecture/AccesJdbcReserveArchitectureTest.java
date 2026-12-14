package ca.vinaitsolution.telesoin.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.jpa.repository.Query;

/**
 * US-609-h (ADR-0229) — les accès ordinaires aux données passent par Spring Data JPA; l'accès JDBC de Spring
 * ({@code JdbcTemplate}, {@code NamedParameterJdbcTemplate}, {@code JdbcClient}…) est réservé aux classes énumérées.
 *
 * <p>La liste blanche est dans {@code src/test/resources/architecture/acces-jdbc-admis/}, un fichier par motif :
 * {@code securite-sgbd.txt}, la couche de sécurité de la base, qui reste en SQL par SGBD; un fichier par lot de
 * portage ({@code h-1.txt}…) ou d'arbitrage ({@code a-arbitrer.txt}), que le lot supprime une fois vidé.
 * Un fichier par lot : deux lots menés en parallèle ne touchent pas les mêmes lignes. Chaque ligne nomme une classe
 * et son motif, après {@code #}.
 *
 * <p>Sous JPA, aucune requête native ({@code @Query(nativeQuery = true)}, {@code @NativeQuery},
 * {@code createNativeQuery}) : ce qui reste propre à un SGBD appartient à la couche de sécurité, en JDBC et admis ici.
 *
 * <p>La liste ne fait que raccourcir : une entrée qui n'emploie plus JDBC fait échouer l'essai, pour qu'une exception
 * ne survive pas au portage de sa classe.
 */
@DisplayName("Accès JDBC réservé à la couche de sécurité de la base et aux classes pas encore portées (ADR-0229)")
class AccesJdbcReserveArchitectureTest {

    private static final Path LISTE_BLANCHE = Path.of("src", "test", "resources", "architecture", "acces-jdbc-admis");
    private static final Set<String> ACCES_JDBC = Set.of(
            "org.springframework.jdbc.core.JdbcTemplate",
            "org.springframework.jdbc.core.JdbcOperations",
            "org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate",
            "org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations",
            "org.springframework.jdbc.core.simple.JdbcClient",
            "org.springframework.jdbc.core.simple.SimpleJdbcInsert",
            "org.springframework.jdbc.core.simple.SimpleJdbcCall");

    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .withImportOption(new SansArchivesDEssai())
            .importPackages("ca.vinaitsolution.telesoin");

    /** Une ligne de la liste blanche : la classe admise, son motif, le fichier qui l'admet. */
    record Admission(String classe, String motif, String fichier) {
    }

    private static List<Admission> admissions() {
        try (Stream<Path> fichiers = Files.list(LISTE_BLANCHE)) {
            return fichiers.filter(fichier -> fichier.toString().endsWith(".txt")).sorted()
                    .flatMap(AccesJdbcReserveArchitectureTest::lignes).toList();
        } catch (IOException illisible) {
            throw new UncheckedIOException(illisible);
        }
    }

    private static Stream<Admission> lignes(Path fichier) {
        try {
            return Files.readAllLines(fichier).stream().map(String::strip)
                    .filter(ligne -> !ligne.isEmpty() && !ligne.startsWith("#"))
                    .map(ligne -> admission(ligne, fichier.getFileName().toString()));
        } catch (IOException illisible) {
            throw new UncheckedIOException(illisible);
        }
    }

    private static Admission admission(String ligne, String fichier) {
        int diese = ligne.indexOf('#');
        return diese < 0 ? new Admission(ligne, "", fichier)
                : new Admission(ligne.substring(0, diese).strip(), ligne.substring(diese + 1).strip(), fichier);
    }

    /** Les classes de production qui emploient l'accès JDBC de Spring, par leur nom simple de premier niveau. */
    private static Set<String> employantJdbc() {
        return CLASSES.stream().filter(AccesJdbcReserveArchitectureTest::emploieJdbc)
                .map(AccesJdbcReserveArchitectureTest::premierNiveau)
                .collect(Collectors.toCollection(TreeSet::new));
    }

    private static boolean emploieJdbc(JavaClass classe) {
        return classe.getDirectDependenciesFromSelf().stream().map(Dependency::getTargetClass)
                .anyMatch(cible -> ACCES_JDBC.contains(cible.getName()));
    }

    /* Une classe imbriquée, anonyme ou un lambda compte pour la classe qui l'écrit. */
    private static String premierNiveau(JavaClass classe) {
        String nom = classe.getName();
        return nom.substring(nom.lastIndexOf('.') + 1).split("\\$")[0];
    }

    @Test
    @DisplayName("aucune classe n'emploie l'accès JDBC hors de la liste blanche")
    void aucunAccesJdbcHorsListe() {
        Set<String> admises = admissions().stream().map(Admission::classe).collect(Collectors.toSet());

        assertThat(employantJdbc()).as("accès JDBC hors liste blanche : porter en JPA (ADR-0229), ou justifier "
                + "dans securite-sgbd.txt").isSubsetOf(admises);
    }

    @Test
    @DisplayName("la liste ne fait que raccourcir : chaque entrée emploie encore JDBC")
    void aucuneEntreeSansObjet() {
        Set<String> employant = employantJdbc();
        Set<String> sansObjet = admissions().stream().map(Admission::classe)
                .filter(classe -> !employant.contains(classe)).collect(Collectors.toCollection(TreeSet::new));

        assertThat(sansObjet).as("classes portées : retirer leur ligne de la liste blanche").isEmpty();
    }

    @Test
    @DisplayName("chaque entrée a son motif, et une seule entrée par classe")
    void entreesMotiveesEtUniques() {
        List<Admission> admissions = admissions();
        Map<String, Long> parClasse = admissions.stream()
                .collect(Collectors.groupingBy(Admission::classe, TreeMap::new, Collectors.counting()));

        /*
         * La liste raccourcit à chaque lot porté : un plancher fixe finirait par refuser un lot achevé. Une liste vide,
         * elle, ne peut qu'être mal lue, puisque la couche sécurité (securite-sgbd.txt) y reste en permanence.
         */
        assertThat(admissions).as("la liste blanche est lue").isNotEmpty();
        assertThat(admissions).filteredOn(admission -> admission.motif().isBlank()).as("entrées sans motif").isEmpty();
        assertThat(parClasse).as("classes admises deux fois").allSatisfy((classe, fois) -> assertThat(fois).isOne());
    }

    @Test
    @DisplayName("aucune requête native sous JPA : JPQL, Criteria ou projection, portables par Hibernate")
    void aucuneRequeteNative() {
        Set<String> natives = CLASSES.stream().flatMap(classe -> classe.getMethods().stream())
                .filter(methode -> methode.tryGetAnnotationOfType(Query.class).map(Query::nativeQuery).orElse(false)
                        || methode.isAnnotatedWith(NativeQuery.class))
                .map(methode -> methode.getOwner().getSimpleName() + "." + methode.getName())
                .collect(Collectors.toCollection(TreeSet::new));
        CLASSES.stream().flatMap(classe -> classe.getMethodCallsFromSelf().stream())
                .filter(appel -> appel.getTarget().getName().startsWith("createNative"))
                .forEach(appel -> natives.add(premierNiveau(appel.getOriginOwner()) + "." + appel.getOrigin().getName()));

        assertThat(natives).as("requêtes natives hors de la couche de sécurité de la base (ADR-0229)").isEmpty();
    }

    @Test
    @DisplayName("la couche de sécurité de la base, admise à demeure, reste petite et nommée")
    void coucheDeSecuriteNommee() {
        Set<String> securite = admissions().stream().filter(admission -> admission.fichier().equals("securite-sgbd.txt"))
                .map(Admission::classe).collect(Collectors.toCollection(TreeSet::new));

        /*
         * Douze au plus : la liste fermée finale de l'ADR-0267 (US-609-h13). Les compteurs, l'épuration du journal et
         * les codes des autres établissements y sont passés en JPQL; reste ce que JPQL ne peut dire sans affaiblir une
         * garantie (variables de session, catalogue de la base, rôles de lecture, vues analytiques découvertes à
         * l'exécution, schéma d'une bibliothèque tierce, et l'amorce de la chaîne du journal, que seul un
         * merge … with (updlock, holdlock) sérialise sans interblocage sur SQL Server). Un ajout exige sa propre
         * décision.
         */
        assertThat(securite).contains("EffaceurDeDonneesJdbc", "AnnonceDeLEpurationJdbc", "AmorceDeLaTeteDeChaineJdbc",
                "RegistreDesComptesDeLectureJdbc", "ProducteurDePaquetZip", "SchemaDeLaBase")
                .doesNotContain("CompteurParFenetreJdbc", "CompteurDeBilletsJdbc", "EpurateurDuJournalJdbc",
                        "CodesDesAutresEtablissements")
                .hasSizeLessThanOrEqualTo(12);
    }
}
