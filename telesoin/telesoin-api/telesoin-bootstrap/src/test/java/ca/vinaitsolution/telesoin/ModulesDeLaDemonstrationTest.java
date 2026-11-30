package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * La démonstration montre le produit entier : la migration 205 offre aux établissements de démonstration chaque module
 * non socle que la version déclare. Un module ajouté sans y figurer resterait inactif en démonstration — c'est ce qui
 * était arrivé à neuf modules du soutien à domicile.
 */
@DisplayName("Modules offerts aux établissements de démonstration (migration 205)")
class ModulesDeLaDemonstrationTest {

    private static final Pattern MODULE_NOMME = Pattern.compile("\\('([a-z-]+)'\\)");

    @Test
    @DisplayName("la migration 205 nomme chaque module non socle du catalogue, et aucun autre")
    void chaqueModuleNonSocle() throws Exception {
        Set<String> nonSocles = new TreeSet<>();
        ConfigurationModules configuration = new ConfigurationModules();
        for (Method methode : ConfigurationModules.class.getDeclaredMethods()) {
            if (methode.getReturnType() == DescripteurDeModule.class) {
                DescripteurDeModule module = (DescripteurDeModule) methode.invoke(configuration);
                if (!module.socle()) {
                    nonSocles.add(module.cle().valeur());
                }
            }
        }

        Set<String> offerts = new TreeSet<>();
        try (InputStream migration = getClass().getResourceAsStream(
                "/db/changelog/205-modules-de-la-demonstration.sql")) {
            Matcher nomme = MODULE_NOMME.matcher(new String(migration.readAllBytes(), StandardCharsets.UTF_8));
            while (nomme.find()) {
                offerts.add(nomme.group(1));
            }
        }

        assertThat(nonSocles).isNotEmpty();
        assertThat(offerts).isEqualTo(nonSocles);
    }
}
