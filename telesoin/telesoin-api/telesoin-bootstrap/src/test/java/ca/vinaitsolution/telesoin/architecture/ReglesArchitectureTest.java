package ca.vinaitsolution.telesoin.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.library.Architectures;

/**
 * Tests d'architecture.
 *
 * <p>Les règles de dépendance et le cloisonnement multi-établissements ne sont pas des intentions
 * consignées dans un document : ce sont des <strong>invariantes exécutables</strong>, vérifiées à
 * chaque livraison. C'est ce qui rend vérifiable l'engagement pris à la question 13 de l'avis.
 */
@AnalyzeClasses(
        packages = "ca.vinaitsolution.telesoin",
        importOptions = {ImportOption.DoNotIncludeTests.class, SansArchivesDEssai.class})
class ReglesArchitectureTest {

    @ArchTest
    static final ArchRule LES_DEPENDANCES_POINTENT_VERS_LE_DOMAINE =
            Architectures.layeredArchitecture()
                    .consideringOnlyDependenciesInLayers()
                    .layer("Domaine").definedBy("ca.vinaitsolution.telesoin.domain..")
                    .layer("Application").definedBy("ca.vinaitsolution.telesoin.application..")
                    .layer("Infrastructure").definedBy("ca.vinaitsolution.telesoin.infrastructure..")
                    .whereLayer("Infrastructure").mayNotBeAccessedByAnyLayer()
                    .whereLayer("Application").mayOnlyBeAccessedByLayers("Infrastructure")
                    .whereLayer("Domaine").mayOnlyBeAccessedByLayers("Application", "Infrastructure")
                    .as("les dépendances pointent vers l'intérieur : infrastructure -> application -> domaine");

    @ArchTest
    static final ArchRule LE_DOMAINE_IGNORE_SPRING =
            noClasses().that().resideInAPackage("ca.vinaitsolution.telesoin.domain..")
                    .should().dependOnClassesThat().resideInAnyPackage("org.springframework..")
                    .as("le domaine ne dépend d'aucun framework");

    @ArchTest
    static final ArchRule LE_DOMAINE_IGNORE_LA_PERSISTANCE =
            noClasses().that().resideInAPackage("ca.vinaitsolution.telesoin.domain..")
                    .should().dependOnClassesThat().resideInAnyPackage("jakarta.persistence..", "javax.persistence..")
                    .as("le domaine ne dépend d'aucun ORM");

    @ArchTest
    static final ArchRule LE_DOMAINE_IGNORE_HTTP =
            noClasses().that().resideInAPackage("ca.vinaitsolution.telesoin.domain..")
                    .should().dependOnClassesThat().resideInAnyPackage("jakarta.servlet..", "java.net.http..")
                    .as("le domaine ne dépend d'aucune technologie de transport");

    @ArchTest
    static final ArchRule L_APPLICATION_IGNORE_SPRING =
            noClasses().that().resideInAPackage("ca.vinaitsolution.telesoin.application..")
                    .should().dependOnClassesThat().resideInAnyPackage("org.springframework..")
                    .as("la couche application reste un ensemble de classes ordinaires, câblées par l'assemblage");

    /**
     * Le domaine n'appelle jamais l'horloge du système directement : elle est injectée. C'est la
     * condition d'un test déterministe des fenêtres de tolérance, des échéances et des escalades.
     */
    @ArchTest
    static final ArchRule LE_TEMPS_EST_INJECTE =
            noClasses().that().resideInAnyPackage("ca.vinaitsolution.telesoin.domain..",
                            "ca.vinaitsolution.telesoin.application..")
                    .should().callMethod(java.time.Instant.class, "now")
                    .orShould().callMethod(java.time.LocalDate.class, "now")
                    .orShould().callMethod(java.time.LocalDateTime.class, "now")
                    .orShould().callMethod(System.class, "currentTimeMillis")
                    .as("l'horloge est injectée, jamais appelée directement");

    /** Les entités de persistance ne franchissent jamais la frontière de l'API. */
    @ArchTest
    static final ArchRule LES_ENTITES_JPA_RESTENT_EN_PERSISTANCE =
            classes().that().haveSimpleNameEndingWith("Jpa")
                    .should().resideInAPackage("ca.vinaitsolution.telesoin.infrastructure.persistance..")
                    .as("les entités de persistance demeurent confinées à leur adaptateur");

    @ArchTest
    static final ArchRule LES_CONTROLEURS_N_ACCEDENT_PAS_A_LA_PERSISTANCE =
            noClasses().that().resideInAPackage("ca.vinaitsolution.telesoin.infrastructure.web..")
                    .should().dependOnClassesThat()
                    .resideInAPackage("ca.vinaitsolution.telesoin.infrastructure.persistance..")
                    .as("un contrôleur passe par un cas d'utilisation, jamais directement par la base");

    /**
     * Décision d'architecture AD-36 — le dossier de santé ne s'atteint que par sa porte de lecture.
     *
     * <p>Le dossier de santé est le contexte que tout le monde voudra lire : le tableau de bord,
     * l'édition des seuils, les rapports, l'aide à l'interprétation. Sans couture explicite, le
     * premier besoin d'un champ supplémentaire ferait circuler {@code ProblemeDeSante} partout, et
     * le contexte cesserait d'en être un en trois itérations.
     *
     * <p>Une règle exécutable plutôt qu'une consigne : une consigne se contourne en toute bonne foi
     * un vendredi après-midi ; une construction qui échoue, non.
     *
     * <p>Deux exceptions nommées : le contexte {@code sante} lui-même, et la couche d'infrastructure,
     * qui doit bien connaître les agrégats pour les persister.
     */
    @ArchTest
    static final ArchRule LE_DOSSIER_DE_SANTE_NE_S_ATTEINT_QUE_PAR_SA_PORTE =
            noClasses().that()
                    .resideInAPackage("ca.vinaitsolution.telesoin.domain..")
                    .and().resideOutsideOfPackage("ca.vinaitsolution.telesoin.domain.sante..")
                    .or().resideInAPackage("ca.vinaitsolution.telesoin.application..")
                    .and().resideOutsideOfPackage("ca.vinaitsolution.telesoin.application.sante..")
                    .should().dependOnClassesThat(
                            new com.tngtech.archunit.base.DescribedPredicate<>(
                                    "des agrégats du dossier de santé") {
                                @Override
                                public boolean test(com.tngtech.archunit.core.domain.JavaClass classe) {
                                    String nom = classe.getName();
                                    if (!nom.startsWith("ca.vinaitsolution.telesoin.domain.sante.")) {
                                        return false;
                                    }
                                    // La porte de lecture et le résumé qu'elle rend sont
                                    // précisément ce qui a le droit de circuler.
                                    return !nom.contains("LectureDuDossierDeSante")
                                            && !nom.contains("ResumeSante");
                                }
                            })
                    .as("hors du contexte « santé », seuls LectureDuDossierDeSante et ResumeSante "
                            + "circulent (AD-36)");
}
