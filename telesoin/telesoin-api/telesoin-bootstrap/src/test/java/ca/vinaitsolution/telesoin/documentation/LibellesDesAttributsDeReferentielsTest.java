package ca.vinaitsolution.telesoin.documentation;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.ConfigurationReferentiels;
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
 * L'écran Référentiels nomme chaque attribut d'un type par un libellé lisible, jamais par sa clé technique
 * (« exigeDeuxIntervenants »). Tout attribut déclaré a donc son {@code attribut.<clé>.libelle} : un attribut
 * ajouté sans libellé fait échouer cet essai.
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

    private static Properties charger() throws IOException {
        Properties libelles = new Properties();
        try (InputStreamReader lecteur = new InputStreamReader(Files.newInputStream(LIBELLES), StandardCharsets.UTF_8)) {
            libelles.load(lecteur);
        }
        return libelles;
    }

    private static TypeDeReferentiel invoquer(ConfigurationReferentiels configuration, Method methode) {
        try {
            return (TypeDeReferentiel) methode.invoke(configuration);
        } catch (ReflectiveOperationException erreur) {
            throw new IllegalStateException(methode.getName(), erreur);
        }
    }
}
