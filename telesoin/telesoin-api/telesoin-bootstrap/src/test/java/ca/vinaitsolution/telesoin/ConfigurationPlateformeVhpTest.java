package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.plateforme.vhp.ComposerLeManifesteVhp;
import ca.vinaitsolution.telesoin.application.plateforme.vhp.GardeDuModuleVhp;
import ca.vinaitsolution.telesoin.application.plateforme.vhp.PublierLeManifesteVhp;
import ca.vinaitsolution.telesoin.domain.identite.CatalogueDesPermissions;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.VersionDeLApplication;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.AccesVhpRefuse;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.LocataireVhp;
import ca.vinaitsolution.telesoin.infrastructure.plateforme.vhp.SimulateurPlateformeVhp;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.env.MockEnvironment;

@DisplayName("Configuration de la plateforme VHP, et manifeste tiré des déclarations réelles (US-639, ADR-0271)")
class ConfigurationPlateformeVhpTest {

    private static final LocataireVhp TENANT =
            new LocataireVhp(UUID.fromString("0d5f3c52-8c44-4a43-9d0e-2f6f0f6f1a01"));
    private static final IdentifiantEtablissement CAPITALE = new IdentifiantEtablissement("SQ-CN");
    private static final Set<Role> INTERVENANT = Set.of(Role.ROLE_TS_INTERVENANT);

    private final SimulateurPlateformeVhp plateforme = new SimulateurPlateformeVhp();
    private final ConfigurationPlateformeVhp configuration = new ConfigurationPlateformeVhp();

    @AfterEach
    void arreter() {
        plateforme.close();
    }

    private MockEnvironment branchee() {
        return new MockEnvironment().withProperty("telesoin.vhp.plateforme-url", plateforme.adresse().toString())
                .withProperty("telesoin.vhp.emetteur", plateforme.emetteur().toString())
                .withProperty("telesoin.vhp.client", SimulateurPlateformeVhp.CLIENT)
                .withProperty("telesoin.vhp.client-secret", SimulateurPlateformeVhp.SECRET)
                .withProperty("telesoin.vhp.module", "SAD")
                .withProperty("telesoin.vhp.rattachements", "SQ-CN=" + TENANT);
    }

    private static ComposerLeManifesteVhp.Declarations declarationsReelles() throws Exception {
        ConfigurationModules modules = new ConfigurationModules();
        List<DescripteurDeModule> declares = new ArrayList<>();
        for (Method methode : ConfigurationModules.class.getDeclaredMethods()) {
            if (methode.getReturnType() == DescripteurDeModule.class) {
                declares.add((DescripteurDeModule) methode.invoke(modules));
            }
        }
        CatalogueDesModules catalogue = CatalogueDesModules.constituer(declares);
        return new ConfigurationPlateformeVhp().declarationsDuManifesteVhp(catalogue,
                CatalogueDesPermissions.depuis(catalogue), new ConfigurationNavigation().planDeNavigation(catalogue),
                () -> new VersionDeLApplication("0.1.0-SNAPSHOT", Optional.empty(), Optional.empty()));
    }

    @ParameterizedTest
    @CsvSource({"''", "'  '"})
    @DisplayName("sans adresse de plateforme, rien n'est contrôlé, même si d'autres réglages restent posés")
    void eteinte(String adresse) {
        MockEnvironment reglages = branchee().withProperty("telesoin.vhp.plateforme-url", adresse);

        GardeDuModuleVhp garde = configuration.gardeDuModuleVhp(reglages, Clock.systemUTC());

        assertThatCode(() -> garde.exigerOuvert(CAPITALE, INTERVENANT)).doesNotThrowAnyException();
        assertThat(plateforme.jetonsEmis()).isZero();
    }

    @Test
    @DisplayName("branchée, la garde suit la plateforme pour l'établissement rattaché")
    void branchee_suitLaPlateforme() {
        GardeDuModuleVhp garde = configuration.gardeDuModuleVhp(
                branchee().withProperty("telesoin.vhp.cache", "PT0.001S"), Clock.systemUTC());
        assertThatThrownBy(() -> garde.exigerOuvert(CAPITALE, INTERVENANT)).isInstanceOf(AccesVhpRefuse.class);

        plateforme.activer(TENANT);
        org.awaitility.Awaitility.await().untilAsserted(
                () -> assertThatCode(() -> garde.exigerOuvert(CAPITALE, INTERVENANT)).doesNotThrowAnyException());
    }

    @ParameterizedTest
    @CsvSource({"emetteur, TELESOIN_VHP_EMETTEUR", "client, TELESOIN_VHP_CLIENT",
        "client-secret, TELESOIN_VHP_CLIENT_SECRET", "module, TELESOIN_VHP_MODULE"})
    @DisplayName("branchée à moitié, elle refuse de démarrer en nommant la variable absente")
    void reglageAbsent(String propriete, String variable) {
        MockEnvironment reglages = branchee().withProperty("telesoin.vhp." + propriete, "");

        assertThatIllegalStateException().isThrownBy(() -> configuration.gardeDuModuleVhp(reglages, Clock.systemUTC()))
                .withMessageContaining(variable + " ");
    }

    @Test
    @DisplayName("un rattachement illisible ou un délai nul fait aussi refuser le démarrage")
    void reglageInvalide() {
        assertThatIllegalArgumentException().isThrownBy(() -> configuration.gardeDuModuleVhp(
                branchee().withProperty("telesoin.vhp.rattachements", "SQ-CN"), Clock.systemUTC()));
        assertThatIllegalStateException().isThrownBy(() -> configuration.gardeDuModuleVhp(
                branchee().withProperty("telesoin.vhp.delai", "PT0S"), Clock.systemUTC()))
                .withMessageContaining("TELESOIN_VHP_DELAI");
        assertThatIllegalStateException().isThrownBy(() -> configuration.gardeDuModuleVhp(
                branchee().withProperty("telesoin.vhp.cache", "PT-1S"), Clock.systemUTC()))
                .withMessageContaining("TELESOIN_VHP_CACHE");
    }

    @Test
    @DisplayName("les déclarations réelles de Télésoin font un manifeste que le catalogue VHP admet en entier")
    void manifesteReel() throws Exception {
        PublierLeManifesteVhp publier = configuration.publierLeManifesteVhp(branchee(), Clock.systemUTC(),
                declarationsReelles());

        publier.executer();

        JsonNode manifeste = plateforme.manifeste();
        assertThat(manifeste.path("code").asString()).isEqualTo("SAD");
        assertThat(manifeste.path("version").asString()).isEqualTo("0.1.0");
        assertThat(manifeste.path("fonctionnalites").findValuesAsString("code"))
                .contains("SAD.RAPPORTS", "SAD.COMMUNICATION.MESSAGERIE_USAGER").doesNotContain("SAD.PLATEFORME");
        assertThat(manifeste.path("permissions")).extracting(JsonNode::asText)
                .contains("sad.module.acceder", "sad.dossier-sante-dossier.consigner")
                .noneMatch(permission -> permission.contains("etablissements.gerer"));
        assertThat(manifeste.path("sections").size()).isPositive();
        // Gardé avec les rapports d'essai : c'est ce que le catalogue VHP recevra de cette version.
        Files.writeString(Path.of("target", "manifeste-vhp.json"),
                JsonMapper.builderWithJackson2Defaults().build().writerWithDefaultPrettyPrinter().writeValueAsString(manifeste));
    }

    @Test
    @DisplayName("l'ordonnanceur reprend après une panne sans jamais la propager, puis ne publie plus")
    void reprise() throws Exception {
        OrdonnanceurDuManifesteVhp ordonnanceur = new OrdonnanceurDuManifesteVhp(
                configuration.publierLeManifesteVhp(branchee(), Clock.systemUTC(), declarationsReelles()));
        plateforme.panne(SimulateurPlateformeVhp.Panne.SERVEUR_EN_PANNE);
        assertThatCode(ordonnanceur::publier).doesNotThrowAnyException();
        assertThat(plateforme.manifeste()).isNull();

        plateforme.panne(SimulateurPlateformeVhp.Panne.AUCUNE);
        ordonnanceur.publier();
        JsonNode publie = plateforme.manifeste();
        assertThat(publie).isNotNull();

        ordonnanceur.publier();
        assertThat(plateforme.manifeste()).isSameAs(publie);
    }
}
