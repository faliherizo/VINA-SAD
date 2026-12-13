package ca.vinaitsolution.telesoin.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * US-630 (ADR-0250) — l'exploitation de la plateforme (VINA) ne reçoit que des totaux : ni son cas d'utilisation ni son
 * contrôleur ne touchent au détail des usagers, même pseudonymisé. Les cas d'utilisation le refusent aussi à
 * l'exécution; cet essai garde que le chemin de code n'existe pas.
 */
@DisplayName("Facturation des usagers : l'exploitation ne touche jamais au détail (US-630, ADR-0250)")
class FacturationDesUsagersArchitectureTest {

    private static final String APPLICATION = "ca.vinaitsolution.telesoin.application.facturationusagers.";
    private static final String DOMAINE = "ca.vinaitsolution.telesoin.domain.facturationusagers.";

    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .withImportOption(new SansArchivesDEssai())
            .importPackages("ca.vinaitsolution.telesoin.application.facturationusagers",
                    "ca.vinaitsolution.telesoin.infrastructure.web");

    /** Ce qui porte ou produit le détail des usagers d'un relevé. */
    private static final Set<String> DETAIL = Set.of(
            APPLICATION + "ReleveARediger.detaille",
            APPLICATION + "EtablirLesReleves.detaille",
            DOMAINE + "ReleveClos.lignes",
            APPLICATION + "VuesDeLaFacturationDesUsagers$VueDeLigne.de");

    private static final List<String> COTE_EXPLOITATION = List.of(
            APPLICATION + "FacturationParLExploitation",
            "ca.vinaitsolution.telesoin.infrastructure.web.FacturationDesUsagersExploitationController");

    @Test
    @DisplayName("le cas d'utilisation et le contrôleur de l'exploitation n'appellent rien qui porte le détail")
    void lExploitationNAppelleRienDuDetail() {
        List<String> appels = COTE_EXPLOITATION.stream().map(CLASSES::get).flatMap(this::avecSesClassesInternes)
                .flatMap(classe -> classe.getMethodCallsFromSelf().stream())
                .map(appel -> appel.getTargetOwner().getName() + "." + appel.getName())
                .filter(DETAIL::contains).toList();

        assertThat(appels).isEmpty();
    }

    @Test
    @DisplayName("ni ne dépendent de la vue d'une ligne pseudonymisée")
    void lExploitationNeDependPasDeLaVueDUneLigne() {
        List<String> dependances = COTE_EXPLOITATION.stream().map(CLASSES::get).flatMap(this::avecSesClassesInternes)
                .flatMap(classe -> classe.getDirectDependenciesFromSelf().stream())
                .map(dependance -> dependance.getTargetClass().getName())
                .filter(cible -> cible.endsWith("$VueDeLigne")).toList();

        assertThat(dependances).isEmpty();
    }

    @Test
    @DisplayName("l'essai voit bien le détail là où l'établissement le demande")
    void lEssaiVoitLeDetailCoteEtablissement() {
        List<String> appels = Stream.of(CLASSES.get(APPLICATION + "FacturationDeLEtablissement"))
                .flatMap(this::avecSesClassesInternes)
                .flatMap(classe -> classe.getMethodCallsFromSelf().stream())
                .map(appel -> appel.getTargetOwner().getName() + "." + appel.getName())
                .filter(DETAIL::contains).toList();

        assertThat(appels).contains(APPLICATION + "ReleveARediger.detaille",
                APPLICATION + "EtablirLesReleves.detaille");
    }

    private Stream<JavaClass> avecSesClassesInternes(JavaClass classe) {
        return Stream.concat(Stream.of(classe), CLASSES.stream()
                .filter(autre -> autre.getName().startsWith(classe.getName() + "$")));
    }
}
