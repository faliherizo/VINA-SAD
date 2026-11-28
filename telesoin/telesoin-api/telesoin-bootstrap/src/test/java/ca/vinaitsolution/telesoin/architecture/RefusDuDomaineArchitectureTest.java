package ca.vinaitsolution.telesoin.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Critère 1.2 (ADR-0123) — les refus du domaine passent aux clés de traduction, et ceux qui restent rédigés
 * seulement en français ne font que diminuer.
 *
 * <p>Contrôlé au texte des sources : un refus construit par {@code new RegleMetierViolee(…)},
 * {@code new AccesRefuse(…)} ou {@code new RessourceIntrouvable(…)} porte sa clé ({@code "refus.…"}) en premier
 * argument, ou il compte parmi les refus restants. Le plafond est le nombre restant réel : un refus passé aux clés
 * oblige à l'abaisser, un refus nouveau sans clé le dépasse.
 *
 * <p>Chaque refus passé aux clés est confronté aux fichiers de référence : sa clé est déclarée en français avec,
 * mot pour mot, le gabarit que le code rédige — c'est ce texte que voit une page servie en français —, et elle est
 * traduite en anglais.
 */
@DisplayName("Refus du domaine passés aux clés de traduction (critère 1.2, ADR-0123)")
class RefusDuDomaineArchitectureTest {

    /** Les refus construits sans clé, au dernier lot. Ne fait que baisser. */
    private static final int PLAFOND_DES_REFUS_SANS_CLE = 1313;

    private static final List<Path> SOURCES = List.of(
            Path.of("..", "telesoin-domain", "src", "main", "java"),
            Path.of("..", "telesoin-application", "src", "main", "java"),
            Path.of("..", "telesoin-infrastructure", "src", "main", "java"),
            Path.of("src", "main", "java"));
    private static final Path REFUS = Path.of("..", "telesoin-infrastructure", "src", "main", "resources", "i18n");

    private static final Pattern CONSTRUCTION = Pattern.compile(
            "new (?:RegleMetierViolee|AccesRefuse|RessourceIntrouvable)\\(\\s*(\"refus\\.)?");
    private static final String LITTERAL = "\"(?:[^\"\\\\\\n]|\\\\.)*\"";
    /* Un refus typé (C-2026-006 : UsagerHorsDeLEtablissement) passe sa clé à son parent par super(…). */
    private static final Pattern AVEC_CLE = Pattern.compile(
            "(?:new (?:RegleMetierViolee|AccesRefuse|RessourceIntrouvable)|super)\\(\\s*\"(refus\\.[a-z0-9.-]+)\",\\s*("
                    + LITTERAL + "(?:\\s*\\+\\s*" + LITTERAL + ")*)\\s*[,)]");
    private static final Pattern MORCEAU = Pattern.compile(LITTERAL);

    @Test
    @DisplayName("les refus sans clé ne dépassent pas le plafond, et le plafond suit le nombre restant")
    void plafondDesRefusSansCle() {
        long sansCle = sources().mapToLong(source -> {
            Matcher trouve = CONSTRUCTION.matcher(source);
            long compte = 0;
            while (trouve.find()) {
                compte += trouve.group(1) == null ? 1 : 0;
            }
            return compte;
        }).sum();

        assertThat(sansCle).as("refus construits sans clé de traduction (plafond %d) : passez-les aux clés"
                + " (ADR-0123)", PLAFOND_DES_REFUS_SANS_CLE).isLessThanOrEqualTo(PLAFOND_DES_REFUS_SANS_CLE);
        assertThat(sansCle).as("des refus sont passés aux clés : abaissez le plafond à %d", sansCle)
                .isEqualTo(PLAFOND_DES_REFUS_SANS_CLE);
    }

    @Test
    @DisplayName("chaque refus passé aux clés est déclaré en français, mot pour mot, et traduit en anglais")
    void chaqueCleEstDeclareeEtTraduite() {
        Properties francais = lire("refus_fr.properties");
        Properties anglais = lire("refus_en.properties");
        List<String> ecarts = new ArrayList<>();
        SortedSet<String> cles = new TreeSet<>();
        sources().forEach(source -> {
            Matcher trouve = AVEC_CLE.matcher(source);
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

    private static Stream<String> sources() {
        return SOURCES.stream().flatMap(racine -> {
            try (Stream<Path> fichiers = Files.walk(racine)) {
                return fichiers.filter(fichier -> fichier.toString().endsWith(".java")).toList().stream();
            } catch (IOException erreur) {
                throw new UncheckedIOException(erreur);
            }
        }).map(fichier -> {
            try {
                return Files.readString(fichier);
            } catch (IOException erreur) {
                throw new UncheckedIOException(erreur);
            }
        });
    }
}
