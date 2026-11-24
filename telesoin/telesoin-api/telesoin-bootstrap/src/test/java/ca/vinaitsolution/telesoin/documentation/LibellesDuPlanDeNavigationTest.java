package ca.vinaitsolution.telesoin.documentation;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Critère 1.2 (ADR-0087) — le fichier de référence des libellés de l'interface et le plan de navigation de
 * l'interface disent la même chose.
 *
 * <p>Le plan garde son texte français : c'est ce qu'il affiche tant qu'aucune surcharge n'est connue (avant la
 * connexion, ou serveur injoignable). Ce texte doit être, mot pour mot, la valeur livrée du fichier
 * {@code i18n/interface_fr.properties}, et chaque entrée du plan doit y avoir ses deux clés — sans quoi
 * l'établissement renommerait un menu qui n'existe plus, ou ne pourrait pas renommer celui qu'il voit.
 */
@DisplayName("Libellés de l'interface : le plan de navigation et le fichier de référence concordent (ADR-0087)")
class LibellesDuPlanDeNavigationTest {

    private static final Path PLAN = Path.of("..", "..", "telesoin-ui", "src", "app", "noyau", "plan-de-navigation.ts");
    private static final Path REFERENCE =
            Path.of("..", "telesoin-infrastructure", "src", "main", "resources", "i18n", "interface_fr.properties");
    private static final Pattern PROPRIETE = Pattern.compile(
            "^( +)(cle|libelle|chemin|precision):\\s*(?:'((?:[^'\\\\]|\\\\.)*)'|\"((?:[^\"\\\\]|\\\\.)*)\")",
            Pattern.MULTILINE);
    private static final int GROUPE = 4;

    /** Les clés que le plan déclare, avec son texte, dans l'ordre où l'interface les forme. */
    static Map<String, String> clesDuPlan(String source) {
        Map<String, String> cles = new TreeMap<>();
        Matcher trouve = PROPRIETE.matcher(source);
        String groupe = null;
        String chemin = null;
        String libelle = null;
        while (trouve.find()) {
            String nom = trouve.group(2);
            String valeur = (trouve.group(3) != null ? trouve.group(3) : trouve.group(4)).replace("\\'", "'");
            boolean deGroupe = trouve.group(1).length() == GROUPE;
            switch (nom) {
                case "cle" -> groupe = valeur;
                case "chemin" -> chemin = valeur.substring(1).replace('/', '.');
                case "precision" -> {
                    cles.put("navigation.%s.%s.libelle".formatted(groupe, chemin), libelle);
                    cles.put("navigation.%s.%s.precision".formatted(groupe, chemin), valeur);
                }
                default -> {
                    if (deGroupe) {
                        cles.put("navigation.%s.libelle".formatted(groupe), valeur);
                    } else {
                        libelle = valeur;
                    }
                }
            }
        }
        return cles;
    }

    private static Map<String, String> reference() throws IOException {
        Properties proprietes = new Properties();
        try (Reader lecteur = Files.newBufferedReader(REFERENCE, StandardCharsets.UTF_8)) {
            proprietes.load(lecteur);
        }
        Map<String, String> navigation = new TreeMap<>();
        proprietes.stringPropertyNames().stream().filter(cle -> cle.startsWith("navigation."))
                .forEach(cle -> navigation.put(cle, proprietes.getProperty(cle)));
        return navigation;
    }

    @Test
    @DisplayName("chaque groupe et chaque entrée du plan a ses clés, et le texte du plan est la valeur livrée")
    void concordance() throws IOException {
        Map<String, String> plan = clesDuPlan(Files.readString(PLAN, StandardCharsets.UTF_8));

        assertThat(plan).as("groupes et entrées du plan").hasSizeGreaterThan(100);
        assertThat(plan).as("plan-de-navigation.ts contre i18n/interface_fr.properties").isEqualTo(reference());
    }

    @Test
    @DisplayName("la lecture du plan forme les clés comme l'interface : groupe, puis chemin aux points")
    void formation() {
        String plan = """
                  {
                    cle: 'administration',
                    libelle: 'Administration',
                    entrees: [
                      {
                        libelle: "Comptes de l'établissement",
                        chemin: '/exploitation/modules',
                        precision:
                          'Ce que la version \\'déployée\\' sait offrir',
                      },
                """;

        assertThat(clesDuPlan(plan)).containsExactly(
                Map.entry("navigation.administration.exploitation.modules.libelle", "Comptes de l'établissement"),
                Map.entry("navigation.administration.exploitation.modules.precision",
                        "Ce que la version 'déployée' sait offrir"),
                Map.entry("navigation.administration.libelle", "Administration"));
    }
}
