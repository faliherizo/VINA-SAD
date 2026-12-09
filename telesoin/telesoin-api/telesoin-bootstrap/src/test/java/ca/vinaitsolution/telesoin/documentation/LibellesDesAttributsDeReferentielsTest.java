package ca.vinaitsolution.telesoin.documentation;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.ConfigurationModules;
import ca.vinaitsolution.telesoin.ConfigurationReferentiels;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.referentiel.TypeDeReferentiel;
import java.io.IOException;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * L'écran Référentiels nomme chaque type et chaque attribut par un libellé lisible, jamais par sa clé technique
 * (« contexte-d-intervention », « exigeDeuxIntervenants »). Tout type annoncé a donc son
 * {@code referentiel.<clé>.libelle} et tout attribut son {@code attribut.<clé>.libelle} : un ajout sans libellé fait
 * échouer cet essai. L'écran Paramètres nomme de même chaque paramètre par son {@code parametre.<clé>.libelle}.
 */
@DisplayName("Libellés des attributs des référentiels")
class LibellesDesAttributsDeReferentielsTest {

    private static final Path LIBELLES =
            Path.of("..", "telesoin-infrastructure", "src", "main", "resources", "i18n", "libelles.properties");

    @Test
    @DisplayName("chaque attribut déclaré par un type de référentiel a son libellé")
    void chaqueAttributALibelle() throws Exception {
        Properties libelles = charger();
        ConfigurationReferentiels configuration = new ConfigurationReferentiels();
        List<String> cles = Arrays.stream(ConfigurationReferentiels.class.getDeclaredMethods())
                .filter(methode -> methode.getReturnType() == TypeDeReferentiel.class)
                .filter(methode -> methode.getParameterCount() == 0 && Modifier.isPublic(methode.getModifiers()))
                .map(methode -> invoquer(configuration, methode))
                .flatMap(type -> type.attributs().champs().stream())
                .map(ChampDeConfiguration::cle).distinct().toList();

        assertThat(cles).as("au moins un attribut est déclaré").isNotEmpty();
        assertThat(cles).as("attributs sans « attribut.<clé>.libelle »")
                .allMatch(cle -> libelles.getProperty("attribut." + cle + ".libelle", "").length() > 0);
    }

    @Test
    @DisplayName("chaque type de référentiel annoncé par un module a son libellé")
    void chaqueTypeALibelle() throws Exception {
        Properties libelles = charger();
        ConfigurationModules configuration = new ConfigurationModules();
        List<String> types = Arrays.stream(ConfigurationModules.class.getDeclaredMethods())
                .filter(methode -> methode.getReturnType() == DescripteurDeModule.class)
                .filter(methode -> methode.getParameterCount() == 0 && Modifier.isPublic(methode.getModifiers()))
                .map(methode -> (DescripteurDeModule) invoquer(configuration, methode))
                .flatMap(module -> module.referentiels().stream())
                .distinct().sorted().toList();

        assertThat(types).as("au moins un type est annoncé").isNotEmpty();
        assertThat(types).as("types sans « referentiel.<clé>.libelle » : l'écran montrerait leur clé")
                .allMatch(type -> libelles.getProperty("referentiel." + type + ".libelle", "").length() > 0);
    }

    @Test
    @DisplayName("chaque paramètre déclaré par un module a son libellé, et son module aussi")
    void chaqueParametreALibelle() throws Exception {
        Properties libelles = charger();
        ConfigurationModules configuration = new ConfigurationModules();
        List<DescripteurDeModule> modules = Arrays.stream(ConfigurationModules.class.getDeclaredMethods())
                .filter(methode -> methode.getReturnType() == DescripteurDeModule.class)
                .filter(methode -> methode.getParameterCount() == 0 && Modifier.isPublic(methode.getModifiers()))
                .map(methode -> (DescripteurDeModule) invoquer(configuration, methode))
                .filter(module -> !module.parametres().champs().isEmpty())
                .toList();
        List<String> cles = modules.stream().flatMap(module -> module.parametres().champs().stream())
                .map(ChampDeConfiguration::cle).distinct().sorted().toList();

        assertThat(cles).as("au moins un paramètre est déclaré").isNotEmpty();
        assertThat(cles).as("paramètres sans « parametre.<clé>.libelle » : l'écran Paramètres montrerait leur clé")
                .filteredOn(cle -> libelles.getProperty("parametre." + cle + ".libelle", "").isEmpty()).isEmpty();
        assertThat(modules).as("modules à paramètres sans libellé")
                .filteredOn(module -> libelles.getProperty(module.cleLibelle(), "").isEmpty()).isEmpty();
    }

    private static Properties charger() throws IOException {
        Properties libelles = new Properties();
        try (InputStreamReader lecteur = new InputStreamReader(Files.newInputStream(LIBELLES), StandardCharsets.UTF_8)) {
            libelles.load(lecteur);
        }
        return libelles;
    }

    private static TypeDeReferentiel invoquer(ConfigurationReferentiels configuration, Method methode) {
        return (TypeDeReferentiel) invoquer((Object) configuration, methode);
    }

    private static Object invoquer(Object configuration, Method methode) {
        try {
            return methode.invoke(configuration);
        } catch (ReflectiveOperationException erreur) {
            throw new IllegalStateException(methode.getName(), erreur);
        }
    }
}
