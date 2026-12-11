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
 * US-609-d (ADR-0213) : les adaptateurs JDBC lisent de façon portable, par le dialecte du SGBD servi.
 *
 * <p>Quatre écritures propres à PostgreSQL ne doivent plus apparaître dans un adaptateur porté :
 * <ul>
 *   <li>un UUID lu par le pilote ({@code getObject(…, UUID.class)}, {@code queryForList(…, UUID.class)},
 *       {@code query(UUID.class)}) au lieu de {@code DialecteSql.lireUuid};</li>
 *   <li>une borne écrite {@code limit …} ou {@code offset …} au lieu de {@code DialecteSql.limiter / paginer};</li>
 *   <li>une conversion {@code ::uuid};</li>
 *   <li>un booléen littéral comparé dans une requête ({@code = true}, {@code :tous = true}) au lieu d'un paramètre
 *       lié — SQL Server n'a pas de littéral booléen, l'erreur n'y apparaîtrait qu'à l'exécution.</li>
 * </ul>
 *
 * <p>Seules les classes à accès JDBC sont lues (comme l'inventaire 19). Les classes qui ne sont pas encore portées
 * sont énumérées une à une avec le lot qui les portera; la liste ne fait que raccourcir : une entrée qui ne
 * correspond plus à rien fait échouer l'essai, pour qu'une exception levée ne survive pas à sa raison.
 */
@DisplayName("Lectures portables par le dialecte du SGBD (US-609-d, ADR-0213)")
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
                    Pattern.CASE_INSENSITIVE));

    /** Classe pas encore portée → lot qui la portera, et pourquoi elle n'est pas de US-609-d. */
    private static final Map<String, String> PAS_ENCORE_PORTEES = Map.ofEntries(
            Map.entry("AppelsDesOccurrencesJdbc", "US-609-e : upsert (on conflict)"),
            Map.entry("BilletterieJdbc", "US-609-e : upsert (on conflict … returning)"),
            Map.entry("BoiteDEnvoiJdbc", "US-609-e : upsert (on conflict)"),
            Map.entry("DepotAppelsDeFilJdbc", "US-609-e : upsert (on conflict)"),
            Map.entry("DepotCyclesDeVieJdbc", "US-609-e : upsert (on conflict)"),
            Map.entry("DepotEchangesJdbc", "US-609-e : upserts (on conflict, 5)"),
            Map.entry("DepotEvaluationsRsipaJdbc", "US-609-e : upsert (on conflict)"),
            Map.entry("DepotFaitsICLSCJdbc", "US-609-e : upsert (on conflict)"),
            Map.entry("DepotFinsDeContratJdbc", "US-609-e : upserts (on conflict, 3)"),
            Map.entry("DepotMessagesDInterfaceJdbc", "US-609-e : upsert (on conflict), agrégats propres"),
            Map.entry("DepotPlansPartagesJdbc", "US-609-e : upserts (on conflict)"),
            Map.entry("DepotTracesReconstitueesJdbc", "US-609-e : upsert (on conflict)"),
            Map.entry("LiensDeConsultationJdbc", "US-609-e : upsert (on conflict)"),
            Map.entry("Repositories", "US-609-e : upsert natif du parc; ses booléens sont du JPQL, traduit par "
                    + "Hibernate"),
            Map.entry("ProducteurDePaquetZip", "US-609-e/f : module donnees (exports de tout le schéma, catalogue)"),
            Map.entry("EpurateurDuJournalJdbc", "US-609-f : variable de session posée par l'adaptateur"),
            Map.entry("SchemaDeLaBase", "US-609-f : catalogue de la base (databasechangelog, pg_*)"));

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
