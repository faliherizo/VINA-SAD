package ca.vinaitsolution.telesoin.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.clientexterne.ScopeDEchange;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Critères 8.4 et 19.2 (ADR-0096) : l'API d'échange externe, en règles vérifiées.
 *
 * <ul>
 *   <li>aucun point d'entrée externe sans scope : chaque méthode exige l'un des scopes du domaine;</li>
 *   <li>l'API externe ne contourne pas le cloisonnement : sa façade ne touche ni aux dépôts, ni au cloisonnement de
 *       la base, ni à l'identité de la requête; elle passe aux points d'entrée du portail, sous le compte de service;</li>
 *   <li>elle vit sous un préfixe versionné que seule sa chaîne de sécurité sert, et nulle part ailleurs.</li>
 * </ul>
 */
@DisplayName("API d'échange externe : scope exigé partout, aucun contournement du cloisonnement (ADR-0096)")
class ApiExterneArchitectureTest {

    private static final String EXTERNE = "ca.vinaitsolution.telesoin.infrastructure.web.externe";
    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            // Les classes d'essai des modules voisins arrivent par leur archive « -tests » : elles ne sont pas l'API.
            .withImportOption(emplacement -> !emplacement.contains("-tests.jar")
                    && !emplacement.contains("/test-classes/"))
            .importPackages("ca.vinaitsolution.telesoin");
    private static final List<Class<? extends java.lang.annotation.Annotation>> ADRESSES = List.of(GetMapping.class,
            PostMapping.class, PutMapping.class, DeleteMapping.class, PatchMapping.class, RequestMapping.class);

    @Test
    @DisplayName("chaque point d'entrée externe exige un scope du domaine, et chaque scope ouvre au moins une adresse")
    void aucunPointDEntreeSansScope() {
        Set<String> attendues = Arrays.stream(ScopeDEchange.values())
                .map(scope -> "hasAuthority('SCOPE_" + scope.code() + "')").collect(Collectors.toSet());
        List<JavaMethod> pointsDEntree = controleursExternes().stream().flatMap(classe -> classe.getMethods().stream())
                .filter(ApiExterneArchitectureTest::estUnPointDEntree).toList();

        assertThat(pointsDEntree).isNotEmpty();
        assertThat(pointsDEntree).allSatisfy(methode -> assertThat(exigence(methode))
                .as("scope exigé par %s", methode.getFullName()).isPresent().get().isIn(attendues));
        assertThat(pointsDEntree.stream().map(ApiExterneArchitectureTest::exigence).flatMap(Optional::stream))
                .containsAll(attendues);
    }

    @Test
    @DisplayName("la façade externe ne touche ni aux dépôts, ni au cloisonnement, ni à l'identité de la requête")
    void aucunContournement() {
        noClasses().that().resideInAPackage(EXTERNE + "..")
                .should().dependOnClassesThat().resideInAnyPackage("..infrastructure.persistance..",
                        "..infrastructure.cloisonnement..", "..domain..", "..infrastructure.securite..")
                .because("l'API externe passe aux points d'entrée du portail, sous le compte de service du client; "
                        + "l'établissement vient de l'enregistrement, jamais de la requête")
                .check(CLASSES);
    }

    @Test
    @DisplayName("les adresses externes sont versionnées sous /api/externe/v<n>, et seule la façade externe s'y trouve")
    void prefixeVersionne() {
        assertThat(controleursExternes()).isNotEmpty().allSatisfy(classe -> assertThat(prefixe(classe))
                .as("préfixe de %s", classe.getName()).matches("/api/externe/v\\d+"));
        List<String> intrus = CLASSES.stream().filter(classe -> classe.isAnnotatedWith(RestController.class))
                .filter(classe -> !classe.getPackageName().startsWith(EXTERNE))
                .filter(classe -> prefixe(classe).startsWith("/api/externe")
                        || classe.getMethods().stream().anyMatch(ApiExterneArchitectureTest::citeLePrefixeExterne))
                .map(JavaClass::getName).toList();
        assertThat(intrus).isEmpty();
    }

    private static List<JavaClass> controleursExternes() {
        return CLASSES.stream().filter(classe -> classe.getPackageName().startsWith(EXTERNE))
                .filter(classe -> classe.isAnnotatedWith(RestController.class)).toList();
    }

    private static boolean estUnPointDEntree(JavaMethod methode) {
        return ADRESSES.stream().anyMatch(methode::isAnnotatedWith);
    }

    private static Optional<String> exigence(JavaMethod methode) {
        return methode.tryGetAnnotationOfType(PreAuthorize.class).map(PreAuthorize::value);
    }

    private static String prefixe(JavaClass classe) {
        return classe.tryGetAnnotationOfType(RequestMapping.class)
                .map(mapping -> mapping.value().length > 0 ? mapping.value()[0] : "").orElse("");
    }

    private static boolean citeLePrefixeExterne(JavaMethod methode) {
        return ADRESSES.stream().filter(methode::isAnnotatedWith).anyMatch(type -> {
            Object valeurs = methode.getAnnotationOfType(type.getName()).get("value").orElse(new String[0]);
            return valeurs instanceof String[] chemins && Arrays.stream(chemins).anyMatch(c -> c.startsWith("/api/externe"));
        });
    }
}
