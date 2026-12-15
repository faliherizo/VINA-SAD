package ca.vinaitsolution.telesoin.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import ca.vinaitsolution.telesoin.persistance.OracleSurDemande;
import ca.vinaitsolution.telesoin.persistance.SurSqlServerReel;
import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import java.lang.annotation.Annotation;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.platform.commons.support.AnnotationSupport;
import org.junit.platform.suite.api.Suite;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.testcontainers.containers.MSSQLServerContainer;

/**
 * Les trois catégories d'essais de la chaîne de livraison (ADR-0183), et la preuve qu'aucun essai n'en sort :
 *
 * <ul>
 *   <li><strong>BDD</strong> : les lanceurs Cucumber, classes {@code @Suite} nommées {@code *BddTest};</li>
 *   <li><strong>intégration</strong> : les autres essais marqués {@link EssaiDIntegration} (étiquette JUnit
 *       {@code integration});</li>
 *   <li><strong>unitaires</strong> : tout le reste.</li>
 * </ul>
 *
 * <p>Les profils Maven sélectionnent ces catégories par complément ({@code essais-unitaires} : ni marque ni
 * {@code *BddTest}; {@code essais-integration} : la marque, sans {@code *BddTest}; {@code essais-bdd} :
 * {@code *BddTest}) : leur union est l'ensemble des essais, par construction. Cet essai garantit que le classement est
 * juste : un essai qui démarre un conteneur ou un contexte Spring complet sans la marque tomberait dans l'étape
 * unitaire, censée n'exiger ni Docker ni base; un lanceur BDD mal nommé tomberait dans une autre étape.
 *
 * <p>Portée : les essais de l'application, de l'infrastructure et de l'amorçage (chemin de classes de ce module, par
 * les archives « -tests »). Le domaine n'a ni Spring ni Testcontainers parmi ses dépendances : il ne peut contenir que
 * des essais unitaires et son lanceur BDD, nommé selon la règle.
 */
@DisplayName("Catégories des essais : unitaires, intégration, BDD — chacun dans exactement une (ADR-0183)")
class CategoriesDesEssaisTest {

    private static final String RACINE = "ca.vinaitsolution.telesoin";
    private static final String SUFFIXE_BDD = "BddTest";
    private static final Set<String> ANNOTATIONS_D_ESSAI = Set.of("org.junit.jupiter.api.Test",
            "org.junit.jupiter.params.ParameterizedTest", "org.junit.jupiter.api.RepeatedTest",
            "org.junit.jupiter.api.TestFactory", "org.junit.jupiter.api.TestTemplate");

    private static final String SOCLE_ORACLE = "ca.vinaitsolution.telesoin.persistance.SurOracleReel";

    private static final String MOTEUR_OLLAMA = "ca.vinaitsolution.telesoin.infrastructure.MoteurOllamaDEssai";

    private static JavaClasses essais;

    @BeforeAll
    static void importer() {
        essais = new ClassFileImporter()
                .withImportOption(emplacement -> emplacement.contains("/test-classes/")
                        || emplacement.contains("-tests.jar"))
                .importPackages(RACINE);
    }

    private static boolean estUnEssai(JavaClass classe) {
        if (classe.getModifiers().contains(JavaModifier.ABSTRACT) || classe.isInterface()) {
            return false;
        }
        return classe.isAnnotatedWith(Suite.class) || classe.getAllMethods().stream()
                .anyMatch(methode -> methode.getAnnotations().stream()
                        .anyMatch(annotation -> ANNOTATIONS_D_ESSAI.contains(annotation.getRawType().getName())));
    }

    private static Class<?> charger(JavaClass classe) {
        try {
            // Sans initialisation : certains essais démarrent leurs conteneurs dans un bloc statique.
            return Class.forName(classe.getName(), false, CategoriesDesEssaisTest.class.getClassLoader());
        } catch (ClassNotFoundException absente) {
            throw new IllegalStateException(absente);
        }
    }

    /** L'étiquette telle que JUnit la voit : héritée, méta-annotée, ou portée par la classe englobante (@Nested). */
    private static boolean estMarque(Class<?> classe) {
        return porte(classe, EssaiDIntegration.ETIQUETTE);
    }

    private static boolean porte(Class<?> classe, String etiquette) {
        for (Class<?> c = classe; c != null; c = c.getEnclosingClass()) {
            if (AnnotationSupport.findRepeatableAnnotations(c, Tag.class).stream()
                    .anyMatch(tag -> tag.value().equals(etiquette))) {
                return true;
            }
        }
        return false;
    }

    private static boolean demarreUnContexteSpring(Class<?> classe) {
        List<Class<? extends Annotation>> amorces = List.of(SpringBootTest.class,
                org.springframework.test.context.ContextConfiguration.class,
                org.springframework.test.context.junit.jupiter.SpringJUnitConfig.class);
        for (Class<?> c = classe; c != null; c = c.getEnclosingClass()) {
            for (Class<? extends Annotation> amorce : amorces) {
                if (AnnotatedElementUtils.hasAnnotation(c, amorce)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Les classes d'essai qui emploient Testcontainers, directement ou par un utilitaire d'essai qui l'emploie. */
    private static Set<String> employantTestcontainers() {
        return employant(cible -> cible.getPackageName().startsWith("org.testcontainers"));
    }

    /** Les classes d'essai qui emploient une classe visée, directement ou par un utilitaire d'essai qui l'emploie. */
    private static Set<String> employant(Predicate<JavaClass> visee) {
        Set<String> employant = new HashSet<>();
        Deque<JavaClass> aVoir = new ArrayDeque<>();
        // Cette garde nomme les conteneurs qu'elle cherche : elle ne les emploie pas.
        essais.stream().filter(classe -> !classe.isEquivalentTo(CategoriesDesEssaisTest.class))
                .filter(classe -> classe.getDirectDependenciesFromSelf().stream()
                .map(Dependency::getTargetClass).anyMatch(visee))
                .forEach(aVoir::add);
        while (!aVoir.isEmpty()) {
            JavaClass classe = aVoir.pop();
            if (!employant.add(classe.getName())) {
                continue;
            }
            classe.getDirectDependenciesToSelf().stream().map(Dependency::getOriginClass)
                    .filter(origine -> essais.contain(origine.getName())).forEach(aVoir::add);
            // Une classe imbriquée qui emploie un conteneur engage sa classe englobante, et inversement.
            classe.getEnclosingClass().ifPresent(aVoir::add);
        }
        return employant;
    }

    @Test
    @DisplayName("un essai qui démarre un conteneur ou un contexte Spring complet porte la marque d'intégration")
    void integrationMarquee() {
        Set<String> testcontainers = employantTestcontainers();
        Set<String> nonMarques = essais.stream().filter(CategoriesDesEssaisTest::estUnEssai)
                .filter(classe -> !classe.getSimpleName().endsWith(SUFFIXE_BDD))
                .filter(classe -> {
                    Class<?> chargee = charger(classe);
                    return (testcontainers.contains(classe.getName()) || demarreUnContexteSpring(chargee))
                            && !estMarque(chargee);
                })
                .map(JavaClass::getName).collect(Collectors.toCollection(TreeSet::new));

        assertThat(nonMarques).as("essais d'intégration sans @EssaiDIntegration : ils tomberaient dans l'étape "
                + "unitaire").isEmpty();
    }

    @Test
    @DisplayName("un essai sur SQL Server porte la marque « sqlserver » : il tourne dans sa tranche, pas dans celles de "
            + "PostgreSQL (ADR-0228)")
    void sqlServerMarque() {
        Set<String> surSqlServer = employant(cible -> cible.getName().equals(MSSQLServerContainer.class.getName()));
        Set<String> nonMarques = surSqlServer.stream().map(essais::get).filter(CategoriesDesEssaisTest::estUnEssai)
                .filter(classe -> !porte(charger(classe), SurSqlServerReel.MARQUE))
                .map(JavaClass::getName).collect(Collectors.toCollection(TreeSet::new));

        assertThat(surSqlServer).as("la règle ne passe pas sur un ensemble vide").hasSizeGreaterThan(10);
        assertThat(nonMarques).as("essais sur SQL Server sans la marque sqlserver").isEmpty();
    }

    @Test
    @DisplayName("un essai sur Oracle porte la marque « oracle » et ne s'exécute que sur demande (ADR-0260)")
    void oracleMarqueEtSurDemande() {
        // Nommée et non référencée : une référence à la classe ferait de cette garde un employeur de Testcontainers.
        Set<String> surOracle = employant(cible -> cible.getName().equals(SOCLE_ORACLE));
        Set<String> fautifs = surOracle.stream().map(essais::get).filter(CategoriesDesEssaisTest::estUnEssai)
                .filter(classe -> {
                    Class<?> chargee = charger(classe);
                    return !porte(chargee, "oracle") || !surDemande(chargee);
                })
                .map(JavaClass::getName).collect(Collectors.toCollection(TreeSet::new));

        assertThat(surOracle).as("la règle ne passe pas sur un ensemble vide").hasSizeGreaterThan(3);
        assertThat(fautifs).as("essais sur Oracle sans la marque oracle ou sans la condition OracleSurDemande : ils "
                + "tourneraient dans les tranches de PostgreSQL").isEmpty();
    }

    @Test
    @DisplayName("un essai sur Ollama porte la marque « ollama » : hors des tranches de PostgreSQL (ADR-0270)")
    void ollamaMarque() {
        // Nommée et non référencée, comme pour Oracle.
        Set<String> surOllama = employant(cible -> cible.getName().equals(MOTEUR_OLLAMA));
        Set<String> nonMarques = surOllama.stream().map(essais::get).filter(CategoriesDesEssaisTest::estUnEssai)
                .filter(classe -> !porte(charger(classe), "ollama"))
                .map(JavaClass::getName).collect(Collectors.toCollection(TreeSet::new));

        assertThat(surOllama).as("la règle ne passe pas sur un ensemble vide").hasSizeGreaterThan(2);
        assertThat(nonMarques).as("essais sur Ollama sans la marque ollama").isEmpty();
    }

    /** L'extension s'hérite : portée par la classe, une classe mère ou la classe englobante (@Nested). */
    private static boolean surDemande(Class<?> classe) {
        for (Class<?> c = classe; c != null; c = c.getEnclosingClass()) {
            if (AnnotationSupport.findRepeatableAnnotations(c, ExtendWith.class).stream()
                    .anyMatch(extension -> Arrays.asList(extension.value()).contains(OracleSurDemande.class))) {
                return true;
            }
        }
        return false;
    }

    @Test
    @DisplayName("les lanceurs BDD sont exactement les classes @Suite nommées *BddTest, hors de l'intégration")
    void lanceursBdd() {
        Set<String> suitesMalNommees = essais.stream().filter(classe -> classe.isAnnotatedWith(Suite.class))
                .filter(classe -> !classe.getSimpleName().endsWith(SUFFIXE_BDD))
                .map(JavaClass::getName).collect(Collectors.toCollection(TreeSet::new));
        Set<String> nommesSansEtreSuites = essais.stream()
                .filter(classe -> classe.getSimpleName().endsWith(SUFFIXE_BDD))
                .filter(classe -> !classe.isAnnotatedWith(Suite.class))
                .map(JavaClass::getName).collect(Collectors.toCollection(TreeSet::new));
        Set<String> bddMarques = essais.stream().filter(classe -> classe.getSimpleName().endsWith(SUFFIXE_BDD))
                .filter(classe -> estMarque(charger(classe)))
                .map(JavaClass::getName).collect(Collectors.toCollection(TreeSet::new));

        assertThat(suitesMalNommees).as("suites hors du profil essais-bdd").isEmpty();
        assertThat(nommesSansEtreSuites).as("*BddTest qui ne lancent pas de scénarios").isEmpty();
        assertThat(bddMarques).as("lanceurs BDD aussi marqués d'intégration : ils compteraient deux fois").isEmpty();
        assertThat(essais.stream().filter(classe -> classe.getSimpleName().endsWith(SUFFIXE_BDD)).count())
                .as("lanceurs de l'application, de l'infrastructure et de l'amorçage").isGreaterThanOrEqualTo(3);
    }

    @Test
    @DisplayName("l'import voit bien les essais des trois modules : la règle ne passe pas sur un ensemble vide")
    void importComplet() {
        Set<String> modules = essais.stream().filter(CategoriesDesEssaisTest::estUnEssai)
                .map(classe -> classe.getPackageName().replace(RACINE + ".", "").split("\\.")[0])
                .collect(Collectors.toSet());
        assertThat(modules).contains("application", "infrastructure", "persistance", "architecture");
    }
}
