package ca.vinaitsolution.telesoin.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.FileSystemResource;

/**
 * Devis 18.11 : aucun secret connu de tous ne part en production. Le profil {@code prod} ne donne aucune
 * valeur de repli aux secrets — l'application refuse de démarrer plutôt que de partir avec une valeur
 * inscrite dans ce dépôt —, et la pile Docker, qui active ce profil, exige chacun d'eux du {@code .env}.
 *
 * <p>Le sel de pseudonymisation n'en est plus un secret d'environnement : il est au coffre de clés, un par
 * établissement (ADR-0101). La variable n'est qu'un repli de développement, que le profil {@code prod} refuse
 * ({@code ConfigurationDesCles.choisirLesSels}) et que la pile ne transmet plus.
 */
@DisplayName("Secrets de production sans valeur de repli (Devis 18.11)")
class SecretsDeProductionSansRepliTest {

    private static final Path CONFIGURATION = Path.of("src/main/resources/application.yml");
    private static final Path PILE = Path.of("../../docker-compose.yml");
    /** Les valeurs du déploiement sur Azure (AKS, ADR-0136) : le seul qui exige coffre et entrepôt. */
    private static final Path VALEURS_AZURE = Path.of("../../deploiement/kubernetes/telesoin/values.yaml");

    private static PropertySource<?> profilDeProduction() throws IOException {
        List<PropertySource<?>> documents = new YamlPropertySourceLoader()
                .load("application", new FileSystemResource(CONFIGURATION));
        return documents.stream()
                .filter(document -> "prod".equals(document.getProperty("spring.config.activate.on-profile")))
                .findFirst().orElseThrow(() -> new AssertionError("aucun document de profil prod"));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"telesoin.media.cle-api",
        "telesoin.media.secret-api", "spring.datasource.password", "spring.liquibase.user", "spring.liquibase.password"})
    @DisplayName("le profil prod lit le secret de l'environnement, sans repli")
    void sansRepliEnProduction(String propriete) throws IOException {
        Object valeur = profilDeProduction().getProperty(propriete);

        assertThat(valeur).as(propriete).isNotNull();
        assertThat(valeur.toString()).as(propriete).matches("\\$\\{[A-Z_]+}");
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"TELESOIN_MEDIA_CLE", "TELESOIN_MEDIA_SECRET",
        "TELESOIN_BD_MOTDEPASSE", "TELESOIN_BD_EXECUTION_MOTDEPASSE"})
    @DisplayName("la pile Docker exige le secret du .env à chaque usage")
    void exigeParLaPile(String variable) throws IOException {
        List<String> usages = Files.readAllLines(PILE, StandardCharsets.UTF_8).stream()
                .filter(ligne -> ligne.contains("${" + variable)).toList();

        assertThat(usages).as(variable).isNotEmpty()
                .allSatisfy(ligne -> assertThat(ligne).contains("${" + variable + ":?"));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"telesoin.cles, TELESOIN_CLES_OBLIGATOIRE", "telesoin.documents, TELESOIN_DOCUMENTS_OBLIGATOIRE"})
    @DisplayName("ADR-0161 note 1 : coffre et entrepôt exigés du seul déploiement Azure, qui le déclare; jamais en bac à sable")
    void coffreEtEntrepotExigesDuSeulDeploiementAzure(String prefixe, String variable) throws IOException {
        PropertySource<?> production = profilDeProduction();

        assertThat(production.getProperty(prefixe + ".obligatoire")).as(prefixe).hasToString("${" + variable + ":false}");
        assertThat(production.getProperty(prefixe + ".bac-a-sable")).as(prefixe).isEqualTo(false);
        assertThat(Files.readString(VALEURS_AZURE, StandardCharsets.UTF_8)).as(variable)
                .containsPattern(variable + ": \"true\"");
        assertThat(Files.readAllLines(PILE, StandardCharsets.UTF_8)).as(variable)
                .filteredOn(ligne -> ligne.contains("${" + variable))
                .allSatisfy(ligne -> assertThat(ligne).contains("${" + variable + ":-false}"));
    }

    @Test
    @DisplayName("le sel de développement reste un repli hors production, nommé comme tel")
    void selDeDeveloppementHorsProduction() throws IOException {
        String configuration = Files.readString(CONFIGURATION, StandardCharsets.UTF_8);

        assertThat(configuration).contains("${TELESOIN_SEL_PSEUDONYMISATION:sel-de-developpement-non-secret}");
    }

    @Test
    @DisplayName("ADR-0101 : en production, le sel est au coffre — la variable est vide par défaut, et la pile ne la passe pas")
    void selAuCoffreEnProduction() throws IOException {
        assertThat(profilDeProduction().getProperty("telesoin.evaluation.sel-pseudonymisation"))
                .hasToString("${TELESOIN_SEL_PSEUDONYMISATION:}");
        assertThat(Files.readAllLines(PILE, StandardCharsets.UTF_8))
                .noneMatch(ligne -> ligne.contains("${TELESOIN_SEL_PSEUDONYMISATION"));
    }
}
