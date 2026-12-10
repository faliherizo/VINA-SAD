package ca.vinaitsolution.telesoin.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Critère 1.2 (ADR-0123, US-604) — les refus du domaine passent aux clés de traduction, et ceux qui restent rédigés
 * seulement en français ne font que diminuer.
 *
 * <p>Contrôlé au texte des sources. La famille des refus est celle de {@code RegleMetierViolee},
 * {@code AccesRefuse} et {@code RessourceIntrouvable}, et de toutes les exceptions spécialisées qui en dérivent,
 * à quelque degré que ce soit (US-604 : {@code ExpressionInvalide}, {@code ModuleInactif},
 * {@code PermissionsIncompatibles}…). Un refus compte parmi ceux « sans clé » :
 * <ul>
 *   <li>construit par {@code new} d'une classe qui reçoit sa clé de l'appelant — un refus de base, ou une exception
 *       spécialisée dont un constructeur commence par {@code (String cle, String …)} — sans la clé
 *       ({@code "refus.…"}) en premier argument;</li>
 *   <li>rédigé par une exception spécialisée qui appelle {@code super(…)} sans clé littérale ni relais de la clé ou
 *       du motif reçus ({@code cle}, {@code motif});</li>
 *   <li>composé par {@code MotifDeRefus.de(…)} ou {@code new MotifDeRefus(…)} sans clé littérale ni relais.</li>
 * </ul>
 * Le plafond est le nombre restant réel : un refus passé aux clés oblige à l'abaisser, un refus nouveau sans clé le
 * dépasse.
 *
 * <p>Chaque refus passé aux clés est confronté aux fichiers de référence : sa clé est déclarée en français avec,
 * mot pour mot, le gabarit que le code rédige — c'est ce texte que voit une page servie en français —, et elle est
 * traduite en anglais.
 */
@DisplayName("Refus du domaine passés aux clés de traduction (critère 1.2, ADR-0123, US-604)")
class RefusDuDomaineArchitectureTest {

    /** Les refus construits sans clé, au dernier lot. Ne fait que baisser. */
    private static final int PLAFOND_DES_REFUS_SANS_CLE = 0;

    private static final List<Path> SOURCES = List.of(
            Path.of("..", "telesoin-domain", "src", "main", "java"),
            Path.of("..", "telesoin-application", "src", "main", "java"),
            Path.of("..", "telesoin-infrastructure", "src", "main", "java"),
            Path.of("src", "main", "java"));
    private static final Path REFUS = Path.of("..", "telesoin-infrastructure", "src", "main", "resources", "i18n");

    private static final Set<String> REFUS_DE_BASE = Set.of("RegleMetierViolee", "AccesRefuse", "RessourceIntrouvable");
    private static final Pattern DERIVATION = Pattern.compile("class (\\w+)(?:<[^>]*>)? extends (\\w+)");
    private static final Pattern RELAIS_DE_LA_CLE = Pattern.compile("\\(String cle, String \\w+");
    private static final Pattern APPEL_AU_PARENT = Pattern.compile("\\bsuper\\(([^;]*)\\);");
    private static final Pattern MOTIF_COMPOSE = Pattern.compile(
            "(?:MotifDeRefus\\.de|new MotifDeRefus)\\(\\s*(\"refus\\.|cle\\b)?");
    private static final String LITTERAL = "\"(?:[^\"\\\\\\n]|\\\\.)*\"";
    private static final Pattern MORCEAU = Pattern.compile(LITTERAL);

    @Test
    @DisplayName("la famille des refus comprend les exceptions spécialisées, à tous les degrés")
    void familleDesRefus() {
        Map<String, Boolean> famille = famille();

        assertThat(famille).containsKeys("RegleMetierViolee", "ExpressionInvalide", "ModuleInactif",
                "FonctionnaliteNonOfferte", "PermissionsIncompatibles", "EmpreinteDisparue",
                "FichierRefuseParLAntivirus", "ConsentementManquant");
        assertThat(famille).as("exceptions spécialisées reconnues").hasSizeGreaterThan(40);
        assertThat(famille.get("ExpressionInvalide")).as("ExpressionInvalide reçoit sa clé de l'appelant").isTrue();
        assertThat(famille.get("ModuleInactif")).as("ModuleInactif rédige lui-même son refus").isFalse();
    }

    @Test
    @DisplayName("les refus sans clé ne dépassent pas le plafond, et le plafond suit le nombre restant")
    void plafondDesRefusSansCle() {
        List<String> sansCle = refusSansCle();

        assertThat(sansCle).as("refus construits sans clé de traduction (plafond %d) : passez-les aux clés"
                + " (ADR-0123)", PLAFOND_DES_REFUS_SANS_CLE).hasSizeLessThanOrEqualTo(PLAFOND_DES_REFUS_SANS_CLE);
        assertThat(sansCle).as("des refus sont passés aux clés : abaissez le plafond à %d", sansCle.size())
                .hasSize(PLAFOND_DES_REFUS_SANS_CLE);
    }

    @Test
    @DisplayName("chaque refus passé aux clés est déclaré en français, mot pour mot, et traduit en anglais")
    void chaqueCleEstDeclareeEtTraduite() {
        Properties francais = lire("refus_fr.properties");
        Properties anglais = lire("refus_en.properties");
        Pattern avecCle = avecCle(famille().keySet());
        List<String> ecarts = new ArrayList<>();
        SortedSet<String> cles = new TreeSet<>();
        sources().values().forEach(source -> {
            Matcher trouve = avecCle.matcher(source);
            while (trouve.find()) {
                String cle = trouve.group(1);
                String gabarit = valeur(trouve.group(2));
                cles.add(cle);
                if (!gabarit.equals(francais.getProperty(cle))) {
                    ecarts.add("%s : le code rédige « %s », le français déclare « %s »"
                            .formatted(cle, gabarit, francais.getProperty(cle)));
                }
                if (anglais.getProperty(cle) == null) {
                    ecarts.add(cle + " : sans traduction anglaise");
                }
            }
        });

        assertThat(ecarts).isEmpty();
        assertThat(francais.stringPropertyNames().stream().filter(cle -> cle.startsWith("refus.")
                        && !cle.startsWith("refus.titre.") && !cle.startsWith("refus.detail.") && !cles.contains(cle)))
                .as("clés de refus déclarées que plus aucun refus ne porte").isEmpty();
    }

    /** Les refus sans clé, chacun nommé par son fichier : c'est ce que le message d'échec doit montrer. */
    private static List<String> refusSansCle() {
        Map<String, Boolean> famille = famille();
        List<String> recoivent = famille.entrySet().stream().filter(Map.Entry::getValue).map(Map.Entry::getKey)
                .toList();
        Pattern construction = Pattern.compile("new (?:" + String.join("|", recoivent) + ")\\(\\s*(\"refus\\.)?");
        List<String> sansCle = new ArrayList<>();
        sources().forEach((fichier, source) -> {
            compter(construction.matcher(source), fichier, "construction", sansCle);
            compter(MOTIF_COMPOSE.matcher(source), fichier, "motif composé", sansCle);
            Matcher derivation = DERIVATION.matcher(source);
            if (derivation.find() && famille.containsKey(derivation.group(1))
                    && !REFUS_DE_BASE.contains(derivation.group(1))) {
                Matcher parent = APPEL_AU_PARENT.matcher(source);
                while (parent.find()) {
                    String arguments = parent.group(1).strip();
                    if (!arguments.contains("\"refus.") && !arguments.matches("(?s)(cle|motif)\\b.*")) {
                        sansCle.add(fichier + " : super(" + arguments + ")");
                    }
                }
            }
        });
        return sansCle;
    }

    private static void compter(Matcher trouve, String fichier, String nature, List<String> sansCle) {
        while (trouve.find()) {
            if (trouve.group(1) == null) {
                sansCle.add(fichier + " : " + nature + " à la position " + trouve.start());
            }
        }
    }

    /**
     * Les classes de la famille des refus, chacune avec vrai si elle reçoit sa clé de l'appelant (les refus de base,
     * et les exceptions spécialisées dotées d'un constructeur {@code (String cle, String …)}).
     */
    private static Map<String, Boolean> famille() {
        Map<String, String> parents = new HashMap<>();
        Map<String, Boolean> relaient = new HashMap<>();
        sources().values().forEach(source -> {
            Matcher derivation = DERIVATION.matcher(source);
            boolean relaie = RELAIS_DE_LA_CLE.matcher(source).find();
            while (derivation.find()) {
                parents.put(derivation.group(1), derivation.group(2));
                relaient.put(derivation.group(1), relaie);
            }
        });
        Map<String, Boolean> famille = new HashMap<>();
        REFUS_DE_BASE.forEach(base -> famille.put(base, true));
        boolean agrandie = true;
        while (agrandie) {
            agrandie = false;
            for (Map.Entry<String, String> derivee : parents.entrySet()) {
                if (famille.containsKey(derivee.getValue()) && !famille.containsKey(derivee.getKey())) {
                    famille.put(derivee.getKey(), relaient.get(derivee.getKey()));
                    agrandie = true;
                }
            }
        }
        return famille;
    }

    /** Un refus à clé littérale suivie de son gabarit : construction, appel au parent ou motif composé. */
    private static Pattern avecCle(Set<String> famille) {
        return Pattern.compile("(?:new (?:" + String.join("|", famille) + ")|super|MotifDeRefus\\.de|new MotifDeRefus)"
                + "\\(\\s*\"(refus\\.[a-z0-9.-]+)\",\\s*(" + LITTERAL + "(?:\\s*\\+\\s*" + LITTERAL + ")*)\\s*[,)]");
    }

    private static String valeur(String litteraux) {
        StringBuilder texte = new StringBuilder();
        Matcher morceau = MORCEAU.matcher(litteraux);
        while (morceau.find()) {
            String brut = morceau.group();
            texte.append(brut, 1, brut.length() - 1);
        }
        return texte.toString().replace("\\\"", "\"").replace("\\'", "'").replace("\\\\", "\\");
    }

    private static Properties lire(String fichier) {
        Properties proprietes = new Properties();
        try (var lecteur = new InputStreamReader(Files.newInputStream(REFUS.resolve(fichier)), StandardCharsets.UTF_8)) {
            proprietes.load(lecteur);
        } catch (IOException erreur) {
            throw new UncheckedIOException(erreur);
        }
        return proprietes;
    }

    /** Le texte de chaque source, par chemin. */
    private static Map<String, String> sources() {
        Map<String, String> textes = new HashMap<>();
        SOURCES.forEach(racine -> {
            try (Stream<Path> fichiers = Files.walk(racine)) {
                fichiers.filter(fichier -> fichier.toString().endsWith(".java"))
                        .forEach(fichier -> textes.put(fichier.toString(), lire(fichier)));
            } catch (IOException erreur) {
                throw new UncheckedIOException(erreur);
            }
        });
        return textes;
    }

    private static String lire(Path fichier) {
        try {
            return Files.readString(fichier);
        } catch (IOException erreur) {
            throw new UncheckedIOException(erreur);
        }
    }
}
