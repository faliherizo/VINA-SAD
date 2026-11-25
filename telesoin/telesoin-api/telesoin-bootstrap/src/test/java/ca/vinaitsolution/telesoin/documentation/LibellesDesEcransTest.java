package ca.vinaitsolution.telesoin.documentation;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Critère 1.2 (ADR-0087, ADR-0108) — les libellés que chaque écran déclare et le fichier de référence
 * disent la même chose.
 *
 * <p>Un écran passé aux clés déclare, dans une constante {@code LIBELLES_…}, chaque clé et sa valeur
 * livrée : c'est ce qu'il affiche tant que le serveur n'a pas rendu les libellés effectifs. Cette valeur
 * doit être, mot pour mot, celle de {@code i18n/interface_fr.properties}; et chaque clé du fichier doit
 * être déclarée par un écran — sans quoi l'établissement renommerait un libellé que personne n'affiche,
 * ou ne pourrait pas renommer celui qu'il voit. Les clés du menu relèvent de
 * {@link LibellesDuPlanDeNavigationTest}.
 */
@DisplayName("Libellés de l'interface : les écrans et le fichier de référence concordent (ADR-0108)")
class LibellesDesEcransTest {

    private static final Path INTERFACE = Path.of("..", "..", "telesoin-ui", "src", "app");
    private static final Path REFERENCE =
            Path.of("..", "telesoin-infrastructure", "src", "main", "resources", "i18n", "interface_fr.properties");
    private static final Pattern CONSTANTE =
            Pattern.compile("export const LIBELLES_\\w+ = \\{(.*?)\\} as const;", Pattern.DOTALL);
    private static final Pattern ENTREE = Pattern.compile(
            "'([a-z][\\w.-]*)':\\s*(?:'((?:[^'\\\\]|\\\\.)*)'|\"((?:[^\"\\\\]|\\\\.)*)\")");
    /** Le bandeau d'environnement est porté par la coquille elle-même (ADR-0087), hors constante. */
    private static final Set<String> HORS_CONSTANTE = Set.of("coquille.environnement.bandeau");

    /** Les clés que déclarent les constantes {@code LIBELLES_…} d'un source, avec leur valeur livrée. */
    static Map<String, String> clesDeclarees(String source) {
        Map<String, String> cles = new TreeMap<>();
        Matcher constante = CONSTANTE.matcher(source);
        while (constante.find()) {
            Matcher entree = ENTREE.matcher(constante.group(1));
            while (entree.find()) {
                String valeur = entree.group(2) != null ? entree.group(2).replace("\\'", "'") : entree.group(3);
                cles.put(entree.group(1), valeur.replace("\\\"", "\""));
            }
        }
        return cles;
    }

    private static Map<String, String> declareesParLInterface() throws IOException {
        Map<String, String> cles = new TreeMap<>();
        try (Stream<Path> fichiers = Files.walk(INTERFACE)) {
            for (Path fichier : fichiers.filter(chemin -> chemin.toString().endsWith(".ts")
                    && !chemin.toString().endsWith(".spec.ts")).toList()) {
                cles.putAll(clesDeclarees(Files.readString(fichier, StandardCharsets.UTF_8)));
            }
        }
        return cles;
    }

    private static Map<String, String> reference() throws IOException {
        Properties proprietes = new Properties();
        try (Reader lecteur = Files.newBufferedReader(REFERENCE, StandardCharsets.UTF_8)) {
            proprietes.load(lecteur);
        }
        Map<String, String> cles = new TreeMap<>();
        proprietes.stringPropertyNames().stream()
                .filter(cle -> !cle.startsWith("navigation.") && !HORS_CONSTANTE.contains(cle))
                .forEach(cle -> cles.put(cle, proprietes.getProperty(cle)));
        return cles;
    }

    @Test
    @DisplayName("chaque clé déclarée par un écran est livrée avec son texte, et chaque clé livrée est déclarée")
    void concordance() throws IOException {
        Map<String, String> ecrans = declareesParLInterface();

        assertThat(ecrans).as("clés déclarées par les écrans").hasSizeGreaterThan(150);
        assertThat(ecrans).as("constantes LIBELLES_… contre i18n/interface_fr.properties").isEqualTo(reference());
    }

    @Test
    @DisplayName("la lecture d'une constante accepte les deux guillemets et ignore ce qui n'en est pas une")
    void lecture() {
        String source = """
                const AUTRE = { 'pas.une-cle': 'ignorée' };
                export const LIBELLES_DE_L_ESSAI = {
                  'ecran.essai.titre': 'Titre',
                  'ecran.essai.aide': "Mode d'emploi",
                  'ecran.essai.long':
                    'Sur deux lignes, l\\'apostrophe échappée',
                } as const;
                """;

        assertThat(clesDeclarees(source)).containsExactly(
                Map.entry("ecran.essai.aide", "Mode d'emploi"),
                Map.entry("ecran.essai.long", "Sur deux lignes, l'apostrophe échappée"),
                Map.entry("ecran.essai.titre", "Titre"));
    }
}
