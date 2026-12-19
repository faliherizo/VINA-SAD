package ca.vinaitsolution.telesoin.performance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Chaque opération que l'API décrit a son échantillonneur dans le scénario JMeter « inventaire » (ADR-0163).
 *
 * <p>Le pendant, côté performance, de la règle des adresses orphelines : une opération ajoutée au code sans que le
 * plan soit régénéré est une opération dont on ne connaît ni la latence ni le comportement sous charge. La chaîne
 * est vérifiée de bout en bout : la description servie par l'API ici même, l'instantané versionné
 * ({@code performance/openapi/telesoin-openapi.json}) d'où le plan est engendré, l'inventaire
 * ({@code performance/jmeter/inventaire/operations.csv}) et le plan lui-même. Que le plan soit exactement ce
 * qu'engendre l'instantané, {@code performance/outils/verifier.sh} le vérifie de son côté.
 */
@EssaiDIntegration
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@DisplayName("Le plan d'inventaire JMeter couvre chaque opération de l'API")
class PlanDInventaireCouvreChaqueOperationTest {

    private static final Path PERFORMANCE = Path.of("../../performance").toAbsolutePath().normalize();
    private static final List<String> VERBES = List.of("get", "post", "put", "patch", "delete");
    private static final Pattern ECHANTILLONNEUR = Pattern.compile("testname=\"SLO-[^\"]* · ([A-Z]+ [^\"]+)\"");
    private static final String REGENERER = " — rafraîchir l'instantané (GET /api/openapi, profil dev) puis lancer "
            + "« python3 -I outils/generer-plan-inventaire.py » dans telesoin/performance (README)";

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper lecteur = JsonMapper.builderWithJackson2Defaults().build();

    @Test
    @DisplayName("l'instantané versionné décrit exactement les opérations que l'API sert")
    void instantaneAJour() throws Exception {
        Set<String> servies = operations(descriptionServie());
        Set<String> instantane = operations(lecteur.readTree(PERFORMANCE.resolve("openapi/telesoin-openapi.json")
                .toFile()));

        assertThat(difference(servies, instantane)).as("opérations servies absentes de l'instantané" + REGENERER)
                .isEmpty();
        assertThat(difference(instantane, servies)).as("opérations de l'instantané que l'API ne sert plus" + REGENERER)
                .isEmpty();
    }

    @Test
    @DisplayName("chaque opération servie a son échantillonneur et sa ligne d'inventaire")
    void chaqueOperationEchantillonnee() throws Exception {
        Set<String> servies = operations(descriptionServie());

        assertThat(difference(servies, echantillonneurs())).as("opérations sans échantillonneur" + REGENERER)
                .isEmpty();
        assertThat(difference(servies, inventaire())).as("opérations absentes de l'inventaire" + REGENERER)
                .isEmpty();
    }

    private JsonNode descriptionServie() throws Exception {
        String corps = mockMvc.perform(get("/api/openapi")
                        .header("X-Telesoin-Utilisateur", "essai.performance")
                        .header("X-Telesoin-Etablissement", "SQ-CN")
                        .header("X-Telesoin-Roles", "ROLE_TS_PILOTAGE"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);        return lecteur.readTree(corps);
    }

    private static Set<String> operations(JsonNode description) {
        Set<String> operations = new TreeSet<>();
        description.path("paths").properties().forEach(chemin -> VERBES.stream()
                .filter(verbe -> chemin.getValue().has(verbe))
                .forEach(verbe -> operations.add(verbe.toUpperCase(Locale.ROOT) + " " + chemin.getKey())));
        return operations;
    }

    private static Set<String> echantillonneurs() throws IOException {
        Matcher noms = ECHANTILLONNEUR.matcher(Files.readString(PERFORMANCE.resolve("jmeter/telesoin-inventaire.jmx")));
        Set<String> operations = new TreeSet<>();
        while (noms.find()) {
            operations.add(noms.group(1));
        }
        return operations;
    }

    private static Set<String> inventaire() throws IOException {
        Set<String> operations = new TreeSet<>();
        Files.readAllLines(PERFORMANCE.resolve("jmeter/inventaire/operations.csv")).stream().skip(1)
                .map(ligne -> ligne.split(",", 3))
                .forEach(colonnes -> operations.add(colonnes[0] + " " + colonnes[1]));
        return operations;
    }

    private static Set<String> difference(Set<String> attendues, Set<String> presentes) {
        Set<String> manquantes = new TreeSet<>(attendues);
        manquantes.removeAll(presentes);
        return manquantes;
    }
}
