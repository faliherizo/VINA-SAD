package ca.vinaitsolution.telesoin.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Critère 13.9 (ADR-0090) : aucune requête exécutée sous la sécurité au niveau des lignes ne compare l'établissement
 * par une inégalité.
 *
 * <p>Sous la RLS, {@code … where etablissement <> :etablissement} ne voit que l'établissement courant et rend donc
 * toujours vide : une garde « aucun autre établissement ne possède ce code » devient muette, l'export emporte les
 * données d'un autre et la destruction les efface. Ce qui doit savoir ce que possèdent les autres passe par une
 * fonction du propriétaire qui ne rend que des codes (Liquibase 133), ou par un contournement nommé
 * ({@code MotifDeContournement}). Les migrations s'exécutent sous le rôle propriétaire : seules les fonctions
 * {@code security definer} de la Liquibase 133 y sont admises, dans les définitions de fonctions.
 */
@DisplayName("Aucune inégalité sur l'établissement sous la sécurité au niveau des lignes (critère 13.9, ADR-0090)")
class GardesInterEtablissementsArchitectureTest {

    private static final List<Path> SOURCES = List.of(
            Path.of("..", "telesoin-domain", "src", "main", "java"),
            Path.of("..", "telesoin-application", "src", "main", "java"),
            Path.of("..", "telesoin-infrastructure", "src", "main", "java"),
            Path.of("src", "main", "java"));

    private static final Path MIGRATIONS = Path.of("src", "main", "resources", "db", "changelog");

    /** Les fonctions du propriétaire qui rendent les codes possédés ailleurs : le mécanisme lui-même. */
    private static final Set<String> MIGRATIONS_ADMISES = Set.of("133-gardes-inter-etablissements.sql");

    /**
     * La lecture portable des codes possédés ailleurs (ADR-0230), en JPQL depuis US-609-h13 (ADR-0267) : ses requêtes ne
     * s'exécutent que sous le contournement nommé {@code VERIFICATION_D_UNICITE}, qui l'emporte sur l'identité
     * ({@code CodesDesAutresEtablissements}), et ne rendent que des codes — le pendant, sur chaque SGBD, des fonctions de
     * la 133.
     */
    private static final Set<String> CLASSES_ADMISES = Set.of("CodesDesAutresEtablissementsRepository.java");

    /** {@code etablissement <> …}, {@code … != :etablissement}, guillemets et alias compris. */
    static final Pattern INEGALITE = Pattern.compile(
            "etablissement\\\\?\"?\\s*(<>|!=)|(<>|!=)\\s*:?\\\\?\"?\\w*\\.?etablissement");

    /** Littéral de chaîne Java : c'est là que vivent les requêtes; le code Java lui-même n'est pas visé. */
    private static final Pattern LITTERAL = Pattern.compile("\"((?:[^\"\\\\]|\\\\.)*)\"");

    @Test
    @DisplayName("le code ne compare jamais l'établissement par une inégalité dans une requête")
    void codeSansInegalite() {
        assertThat(fautifs(SOURCES, ".java", CLASSES_ADMISES)).isEmpty();
    }

    @Test
    @DisplayName("les migrations n'en comparent que dans les fonctions du propriétaire prévues à cet effet")
    void migrationsSansInegalite() {
        assertThat(fautifs(List.of(MIGRATIONS), ".sql", MIGRATIONS_ADMISES)).isEmpty();
    }

    @Test
    @DisplayName("dans le code Java, seuls les littéraux de chaîne sont lus; dans les migrations, les commentaires non")
    void lectureDesRequetes() {
        assertThat(requetes(Path.of("A.java"), "if (etablissement != null) jdbc.sql(\"where etablissement <> ?\")"))
                .isEqualTo("where etablissement <> ? ");
        assertThat(INEGALITE.matcher(requetes(Path.of("A.java"), "if (etablissement != null) {")).find()).isFalse();
        assertThat(requetes(Path.of("a.sql"), "select 1 -- etablissement <> x")).isEqualTo("select 1 ");
    }

    @Test
    @DisplayName("le motif reconnaît les formes d'une inégalité sur l'établissement, et elles seules")
    void motif() {
        assertThat(Stream.of("where etablissement <> :etablissement", "where \\\"etablissement\\\" <> :etablissement",
                "and e.etablissement != ?", "where code <> :etablissement", "a.code != v.etablissement")
                .allMatch(texte -> INEGALITE.matcher(texte).find())).isTrue();
        assertThat(Stream.of("where etablissement = :etablissement", "and etat <> 'CLOS'",
                "e.code = c.etablissement", "auteur <> :lecteur", "portee != PorteeDeLaDestruction.ETABLISSEMENT")
                .noneMatch(texte -> INEGALITE.matcher(texte).find())).isTrue();
    }

    private static List<String> fautifs(List<Path> racines, String extension, Set<String> admis) {
        List<String> fautifs = new ArrayList<>();
        for (Path racine : racines) {
            try (Stream<Path> fichiers = Files.walk(racine)) {
                fichiers.filter(fichier -> fichier.toString().endsWith(extension))
                        .filter(fichier -> !admis.contains(fichier.getFileName().toString()))
                        .forEach(fichier -> lignesFautives(fichier, fautifs));
            } catch (IOException illisible) {
                throw new UncheckedIOException(illisible);
            }
        }
        return fautifs;
    }

    /* SQL : la ligne hors commentaire; Java : ses seuls littéraux de chaîne. */
    private static String requetes(Path fichier, String ligne) {
        if (fichier.toString().endsWith(".sql")) {
            int commentaire = ligne.indexOf("--");
            return commentaire < 0 ? ligne : ligne.substring(0, commentaire);
        }
        StringBuilder litteraux = new StringBuilder();
        LITTERAL.matcher(ligne).results().forEach(trouve -> litteraux.append(trouve.group(1)).append(' '));
        return litteraux.toString();
    }

    private static void lignesFautives(Path fichier, List<String> fautifs) {
        try {
            List<String> lignes = Files.readAllLines(fichier);
            for (int rang = 0; rang < lignes.size(); rang++) {
                if (INEGALITE.matcher(requetes(fichier, lignes.get(rang))).find()) {
                    fautifs.add(fichier.getFileName() + ":" + (rang + 1) + " " + lignes.get(rang).strip());
                }
            }
        } catch (IOException illisible) {
            throw new UncheckedIOException(illisible);
        }
    }
}
