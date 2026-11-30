package ca.vinaitsolution.telesoin.architecture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import ca.vinaitsolution.telesoin.ConfigurationModules;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.infrastructure.plateforme.TraductionParRessources;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * US-103 — le graphe des modules affiché à l'exploitant est celui du code.
 *
 * <p>Sans ce test, la déclaration des dépendances serait une intention : on pourrait activer pour un
 * tenant un module dont le code appelle, en réalité, un module désactivé. Deux invariantes :
 *
 * <ul>
 *   <li>tout contexte métier ({@code domain.X}, {@code application.X}) appartient à un module —
 *       aucun code orphelin, que personne ne pourrait activer ni désactiver;</li>
 *   <li>une classe d'un module ne dépend que de son module, du noyau partagé, et des modules que le
 *       sien requiert, directement ou non.</li>
 * </ul>
 */
@DisplayName("Modules déclarés et code (US-103)")
class ModulesDeclaresArchitectureTest {

    private static final Pattern CONTEXTE =
            Pattern.compile("^ca\\.vinaitsolution\\.telesoin\\.(?:domain|application)\\.(\\w+)(?:\\..*)?$");
    private static final String NOYAU_PARTAGE = "partage";

    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .withImportOption(new SansArchivesDEssai())
            .importPackages("ca.vinaitsolution.telesoin.domain", "ca.vinaitsolution.telesoin.application");

    private static List<DescripteurDeModule> declarations() throws Exception {
        ConfigurationModules configuration = new ConfigurationModules();
        List<DescripteurDeModule> declarations = new ArrayList<>();
        for (Method methode : ConfigurationModules.class.getDeclaredMethods()) {
            if (methode.getReturnType() == DescripteurDeModule.class) {
                declarations.add((DescripteurDeModule) methode.invoke(configuration));
            }
        }
        return declarations;
    }

    private static Optional<String> contexteDe(String paquet) {
        Matcher correspondance = CONTEXTE.matcher(paquet);
        return correspondance.matches() ? Optional.of(correspondance.group(1)) : Optional.empty();
    }

    @Test
    @DisplayName("les déclarations forment un catalogue valide")
    void catalogueValide() throws Exception {
        List<DescripteurDeModule> declarations = declarations();

        assertThat(declarations).hasSizeGreaterThanOrEqualTo(13);
        assertThatCode(() -> CatalogueDesModules.constituer(declarations)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("chaque contexte métier appartient à un module")
    void aucunContexteOrphelin() throws Exception {
        CatalogueDesModules catalogue = CatalogueDesModules.constituer(declarations());
        SortedSet<String> orphelins = new TreeSet<>();
        for (JavaClass classe : CLASSES) {
            contexteDe(classe.getPackageName())
                    .filter(contexte -> !NOYAU_PARTAGE.equals(contexte))
                    .filter(contexte -> catalogue.proprietaireDe(contexte).isEmpty())
                    .ifPresent(orphelins::add);
        }

        assertThat(orphelins).as("contextes qu'aucun module ne déclare").isEmpty();
    }

    /**
     * ADR-0166 (addenda no 1, réponse 14) : la télésurveillance et les objets connectés sont hors du périmètre de
     * l'appel d'offres. Seules leurs extensions — l'espace usager, l'assistance par IA — peuvent les requérir; tout
     * autre module doit rester offert quand ils sont désactivés.
     */
    @Test
    @DisplayName("ADR-0166 : aucun module du soutien à domicile ne requiert la télésurveillance ni les objets connectés")
    void soutienADomicileSansTelesurveillance() throws Exception {
        CatalogueDesModules catalogue = CatalogueDesModules.constituer(declarations());
        Set<CleDeModule> facultatifs = Set.of(new CleDeModule("telesurveillance"), new CleDeModule("objets-connectes"));
        Set<CleDeModule> extensions = Set.of(new CleDeModule("telesurveillance"), new CleDeModule("objets-connectes"),
                new CleDeModule("espace-usager"), new CleDeModule("ia-assistance"));

        List<String> dependants = catalogue.modules().stream().map(DescripteurDeModule::cle)
                .filter(cle -> !extensions.contains(cle))
                .filter(cle -> catalogue.fermetureDesDependances(cle).stream().anyMatch(facultatifs::contains))
                .map(CleDeModule::valeur)
                .toList();

        assertThat(dependants).as("modules du SAD qui exigeraient un module hors périmètre").isEmpty();
        assertThat(catalogue.fermetureDesDependances(new CleDeModule("dossier-sante")))
                .contains(new CleDeModule("prise-en-charge"))
                .doesNotContain(new CleDeModule("telesurveillance"));
    }

    @Test
    @DisplayName("une classe n'emprunte que les modules que le sien requiert")
    void dependancesDeclarees() throws Exception {
        CatalogueDesModules catalogue = CatalogueDesModules.constituer(declarations());
        SortedSet<String> violations = new TreeSet<>();
        for (JavaClass classe : CLASSES) {
            Optional<CleDeModule> module = contexteDe(classe.getPackageName())
                    .flatMap(catalogue::proprietaireDe);
            if (module.isEmpty()) {
                continue;
            }
            SortedSet<CleDeModule> permis = catalogue.fermetureDesDependances(module.get());
            permis.add(module.get());
            classe.getDirectDependenciesFromSelf().forEach(dependance ->
                    contexteDe(dependance.getTargetClass().getPackageName())
                            .flatMap(catalogue::proprietaireDe)
                            .filter(cible -> !permis.contains(cible))
                            .ifPresent(cible -> violations.add("%s (module %s) -> %s (module %s)"
                                    .formatted(classe.getSimpleName(), module.get(),
                                            dependance.getTargetClass().getSimpleName(), cible))));
        }

        assertThat(violations).as("dépendances vers un module non requis").isEmpty();
    }

    @Test
    @DisplayName("aucune migration n'écrit dans le catalogue : seul le code le déclare (RG-103-1)")
    void aucuneMigrationNAlimenteLeCatalogue() throws Exception {
        java.nio.file.Path changelogs = java.nio.file.Path.of("src/main/resources/db/changelog");
        Pattern ecriture = Pattern.compile(
                "(?i)\\b(insert\\s+into|update|merge\\s+into)\\s+module_(catalogue|dependance)\\b");
        List<String> fautifs = new ArrayList<>();
        try (var fichiers = java.nio.file.Files.list(changelogs)) {
            for (java.nio.file.Path fichier : fichiers.toList()) {
                String texte = java.nio.file.Files.readString(fichier);
                if (ecriture.matcher(texte).find()) {
                    fautifs.add(fichier.getFileName().toString());
                }
            }
        }

        assertThat(changelogs).isDirectory();
        assertThat(fautifs).isEmpty();
    }

    @Test
    @DisplayName("chaque module a son libellé traduit (RG-103-6)")
    void libellesTraduits() throws Exception {
        TraductionParRessources traduction = new TraductionParRessources();

        for (DescripteurDeModule declaration : declarations()) {
            assertThat(traduction.traduire(declaration.cleLibelle()))
                    .as("libellé de %s", declaration.cle())
                    .hasValueSatisfying(libelle -> assertThat(libelle).isNotBlank());
        }
        assertThat(traduction.traduire("module.inexistant.libelle")).isEmpty();
    }
}
