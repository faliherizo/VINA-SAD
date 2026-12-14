package ca.vinaitsolution.telesoin.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * US-609-d et e (ADR-0213, ADR-0225, ADR-0226) : les adaptateurs JDBC lisent et écrivent de façon portable, par le
 * dialecte du SGBD servi.
 *
 * <p>Cinq écritures propres à PostgreSQL ne doivent plus apparaître dans un adaptateur porté :
 * <ul>
 *   <li>un UUID lu par le pilote ({@code getObject(…, UUID.class)}, {@code queryForList(…, UUID.class)},
 *       {@code query(UUID.class)}) au lieu de {@code DialecteSql.lireUuid};</li>
 *   <li>une borne écrite {@code limit …} ou {@code offset …} au lieu de {@code DialecteSql.limiter / paginer};</li>
 *   <li>une conversion {@code ::uuid};</li>
 *   <li>un booléen littéral comparé dans une requête ({@code = true}, {@code :tous = true}) au lieu d'un paramètre
 *       lié — SQL Server n'a pas de littéral booléen, l'erreur n'y apparaîtrait qu'à l'exécution;</li>
 *   <li>un upsert écrit ({@code on conflict}, {@code merge … with}) au lieu d'un {@code Upsert} que rédige
 *       {@code DialecteSql.upsert} (US-609-e).</li>
 * </ul>
 *
 * <p>Le JPQL n'est pas lu : Hibernate le traduit dans la langue du SGBD (un booléen JPQL devient {@code 1} ou
 * {@code 0} sur SQL Server). Seule une requête native ({@code nativeQuery = true}) range un dépôt Spring Data parmi les
 * classes à accès JDBC; {@code Repositories} n'en a plus depuis que l'amorce du journal en est sortie (US-609-e),
 * en JPQL depuis US-609-h13 (ADR-0267).
 *
 * <p>Seules les classes à accès JDBC sont lues (comme l'inventaire 19). Les classes qui ne sont pas encore portées
 * sont énumérées une à une avec le lot qui les portera; la liste ne fait que raccourcir : une entrée qui ne
 * correspond plus à rien fait échouer l'essai, pour qu'une exception levée ne survive pas à sa raison.
 */
@DisplayName("Lectures et upserts portables par le dialecte du SGBD (US-609-d et e, ADR-0213)")
class LecturesPortablesArchitectureTest {

    private static final List<Path> SOURCES = List.of(
            Path.of("..", "telesoin-infrastructure", "src", "main", "java"),
            Path.of("src", "main", "java"));

    /** Le dialecte lui-même écrit les bornes et lit les UUID par le pilote : c'est son rôle. */
    private static final String PAQUET_DU_DIALECTE = "sgbd";

    private static final Pattern ACCES_JDBC = Pattern.compile(
            "JdbcTemplate|JdbcClient|NamedParameterJdbcTemplate|nativeQuery\\s*=\\s*true");

    private static final Map<String, Pattern> ECRITURES_PROPRES = Map.of(
            "UUID lu par le pilote", Pattern.compile("getObject\\([^)]*UUID\\.class\\)|[,(]\\s*UUID\\.class\\)"),
            "borne écrite", Pattern.compile("\\blimit\\s+(\\?|\\d|:)|\\boffset\\s+(\\?|\\d|:)",
                    Pattern.CASE_INSENSITIVE),
            "conversion ::uuid", Pattern.compile("::\\s*uuid\\b", Pattern.CASE_INSENSITIVE),
            "booléen littéral", Pattern.compile("(?<![=!<>])(=|<>)\\s*(true|false)\\b(?!\\s*[;,)])"
                    + "|\\bis\\s+(not\\s+)?(true|false)\\b|(?<![=!<>])=\\s*(true|false)\\s*\\)\\s*(and|or)\\b",
                    Pattern.CASE_INSENSITIVE),
            "upsert écrit", Pattern.compile("\\bon\\s+conflict\\b|\\bmerge\\s+(into\\s+)?[\\w.%]+\\s+with\\b",
                    Pattern.CASE_INSENSITIVE));

    /**
     * Classe pas encore portée → lot qui la portera. Vide depuis US-609-f : les deux dernières
     * (l'épurateur du journal, {@code SchemaDeLaBase}) passent par le dialecte (ADR-0227); l'épurateur est en JPQL
     * depuis US-609-h13 (ADR-0267). Une classe qui y
     * reviendrait devrait nommer son lot.
     */
    private static final Map<String, String> PAS_ENCORE_PORTEES = Map.of();

    @Test
    @DisplayName("aucun adaptateur porté n'écrit de lecture propre à PostgreSQL; chaque exception sert encore")
    void lecturesPortables() {
        Map<String, Set<String>> fautifs = fautifs();

        Map<String, Set<String>> nonAdmis = new TreeMap<>(fautifs);
        nonAdmis.keySet().removeAll(PAS_ENCORE_PORTEES.keySet());
        Set<String> exceptionsSansObjet = new TreeSet<>(PAS_ENCORE_PORTEES.keySet());
        exceptionsSansObjet.removeAll(fautifs.keySet());

        assertThat(nonAdmis).as("lectures propres à PostgreSQL hors des classes pas encore portées").isEmpty();
        assertThat(exceptionsSansObjet).as("classes portées depuis : à retirer de PAS_ENCORE_PORTEES").isEmpty();
    }

    @Test
    @DisplayName("le relevé reconnaît chaque écriture propre, et ignore les commentaires et le code Java")
    void releve() {
        assertThat(ecritures("rs.getObject(\"id\", UUID.class)")).containsExactly("UUID lu par le pilote");
        assertThat(ecritures(".params(a).query(UUID.class).list()")).containsExactly("UUID lu par le pilote");
        assertThat(ecritures("\"order by x limit :limite\"")).containsExactly("borne écrite");
        assertThat(ecritures("\"order by x limit 1 offset ?\"")).containsExactly("borne écrite");
        assertThat(ecritures("\"select cast(? as text)::uuid\"")).containsExactly("conversion ::uuid");
        assertThat(ecritures("\"and (:tous = true or e in (:equipes))\"")).containsExactly("booléen littéral");
        assertThat(ecritures("\"where c.actif = true and e.etat = ?\"")).containsExactly("booléen littéral");
        assertThat(ecritures("\"order by x \" + dialecte.limiter(\":limite\")")).isEmpty();
        assertThat(ecritures("\"values (?, ?) on conflict (cle) do nothing\"")).containsExactly("upsert écrit");
        assertThat(ecritures("    merge presence with (holdlock) as cible")).containsExactly("upsert écrit");
        assertThat(ecritures("jdbc.update(dialecte.upsert(OUVRIR), cle);")).isEmpty();
        assertThat(ecritures("boolean tous = true;")).isEmpty();
        assertThat(ecritures("@Column(nullable = false, updatable = false)")).isEmpty();
        assertThat(ecritures(" * {@code reussi = false} dans un commentaire")).isEmpty();
    }

    private static Map<String, Set<String>> fautifs() {
        Map<String, Set<String>> fautifs = new TreeMap<>();
        for (Path racine : SOURCES) {
            try (Stream<Path> fichiers = Files.walk(racine)) {
                fichiers.filter(LecturesPortablesArchitectureTest::adaptateurJdbc).forEach(fichier -> {
                    Set<String> trouvees = new TreeSet<>();
                    lire(fichier).lines().forEach(ligne -> trouvees.addAll(ecritures(ligne)));
                    if (!trouvees.isEmpty()) {
                        fautifs.put(fichier.getFileName().toString().replace(".java", ""), trouvees);
                    }
                });
            } catch (IOException echec) {
                throw new UncheckedIOException(echec);
            }
        }
        return fautifs;
    }

    private static boolean adaptateurJdbc(Path fichier) {
        return fichier.toString().endsWith(".java")
                && !fichier.getParent().getFileName().toString().equals(PAQUET_DU_DIALECTE)
                && ACCES_JDBC.matcher(lire(fichier)).find();
    }

    private static Set<String> ecritures(String ligne) {
        String texte = ligne.strip();
        Set<String> trouvees = new TreeSet<>();
        if (texte.startsWith("*") || texte.startsWith("//") || texte.startsWith("/*")) {
            return trouvees;
        }
        ECRITURES_PROPRES.forEach((nom, motif) -> {
            if (motif.matcher(ligne).find()) {
                trouvees.add(nom);
            }
        });
        return trouvees;
    }

    private static String lire(Path fichier) {
        try {
            return Files.readString(fichier);
        } catch (IOException echec) {
            throw new UncheckedIOException(echec);
        }
    }
}
