package ca.vinaitsolution.telesoin.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.usager.AutorisationDHeures;
import ca.vinaitsolution.telesoin.domain.usager.DepotAutorisationsDHeures;
import ca.vinaitsolution.telesoin.domain.usager.HistoriqueDesAutorisationsDHeures;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Addenda 1, Q27 (ADR-0174) — les heures autorisées en allocation directe (CES/AAD) sont au dossier, et seulement au
 * dossier : les heures effectuées restent au Centre de traitement du CES/AAD, ni importées ni versées à I-CLSC. Cette
 * règle se vérifie ici : aucune classe de l'interfaçage (I-CLSC, HL7, fichiers, ADR-0063, ADR-0170) ne lit les heures
 * autorisées, et seules des classes nommées, chacune avec sa raison, les touchent. En faire partir les heures vers un
 * système externe fait échouer la construction : la décision se prend alors ici, en relecture.
 */
@DisplayName("Heures autorisées CES/AAD : au dossier, jamais transmises (addenda 1, Q27)")
class HeuresAutoriseesHorsICLSCArchitectureTest {

    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .withImportOption(new SansArchivesDEssai())
            .importPackages("ca.vinaitsolution.telesoin");

    private static final Set<String> HEURES_AUTORISEES = Set.of(AutorisationDHeures.class.getName(),
            DepotAutorisationsDHeures.class.getName(), HistoriqueDesAutorisationsDHeures.class.getName());

    /** Les seules classes, hors du modèle lui-même, qui touchent les heures autorisées, et pourquoi. */
    private static final Map<String, String> ADMISES = Map.of(
            "ca.vinaitsolution.telesoin.application.usager.GererLesHeuresAutorisees",
            "le cas d'utilisation du dossier : lire et inscrire, sous les droits de la fiche",
            "ca.vinaitsolution.telesoin.infrastructure.persistance.DepotAutorisationsDHeuresJpa",
            "l'adaptateur de la table heures_autorisees",
            "ca.vinaitsolution.telesoin.infrastructure.persistance.AutorisationDHeuresJpa",
            "la ligne de la table heures_autorisees, traduite de et vers le modèle",
            "ca.vinaitsolution.telesoin.ConfigurationFicheUsager",
            "la racine de composition du dossier");

    @Test
    @DisplayName("aucune classe de l'interfaçage ne lit les heures autorisées")
    void horsDeLInterfacage() {
        noClasses().that().resideInAPackage("..interfacage..")
                .should().dependOnClassesThat().haveNameMatching(
                        "ca\\.vinaitsolution\\.telesoin\\.domain\\.usager\\.(AutorisationDHeures|"
                                + "DepotAutorisationsDHeures|HistoriqueDesAutorisationsDHeures)(\\$.*)?")
                .because("Q27 : les heures autorisées ne sont pas versées à I-CLSC")
                .check(CLASSES);
    }

    @Test
    @DisplayName("seules les classes nommées, chacune pour une raison écrite, touchent les heures autorisées")
    void admissionsNommees() {
        Set<String> touchant = CLASSES.stream()
                .filter(classe -> !HEURES_AUTORISEES.contains(sansClasseInterne(classe)))
                .filter(classe -> classe.getDirectDependenciesFromSelf().stream()
                        .anyMatch(dependance -> HEURES_AUTORISEES.contains(
                                sansClasseInterne(dependance.getTargetClass()))))
                .map(HeuresAutoriseesHorsICLSCArchitectureTest::sansClasseInterne)
                .collect(Collectors.toCollection(TreeSet::new));

        assertThat(touchant).as("une classe nouvelle touche les heures autorisées : nommez-la ici, avec sa raison")
                .isEqualTo(new TreeSet<>(ADMISES.keySet()));
    }

    private static String sansClasseInterne(JavaClass classe) {
        return classe.getName().replaceAll("\\$.*", "");
    }
}
