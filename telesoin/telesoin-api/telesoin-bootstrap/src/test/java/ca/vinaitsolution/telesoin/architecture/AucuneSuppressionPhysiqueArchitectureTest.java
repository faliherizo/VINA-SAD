package ca.vinaitsolution.telesoin.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaField;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaMethodCall;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import jakarta.persistence.EntityManager;
import jakarta.persistence.OneToMany;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/**
 * FONC-T02 (Contrat 10.12) — preuve d'absence de suppression physique : aucun adaptateur n'efface
 * une ligne, sauf celles énumérées ici, chacune avec son motif.
 *
 * <p>Trois portes par lesquelles une ligne disparaît d'une base JPA, et une vérification par porte :
 * <ul>
 *   <li>un appel {@code delete…} / {@code remove…} sur un dépôt Spring Data ou sur
 *       l'{@code EntityManager};</li>
 *   <li>une requête {@code delete} écrite à la main — elle doit porter un nom en {@code delete…},
 *       pour que ses appelants tombent sous la première vérification;</li>
 *   <li>une collection {@code orphanRemoval} : retirer un élément de la liste efface sa ligne.</li>
 * </ul>
 *
 * <p>Les listes blanches ne font que raccourcir : une entrée qui ne correspond plus à rien fait
 * échouer l'essai, pour qu'une exception levée ne survive pas à sa raison.
 */
@DisplayName("Aucune suppression physique de données cliniques (FONC-T02)")
class AucuneSuppressionPhysiqueArchitectureTest {

    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("ca.vinaitsolution.telesoin");

    /** Appelant (classe.méthode) d'une suppression → pourquoi ce n'est pas une donnée clinique. */
    private static final Map<String, String> SUPPRESSIONS_ADMISES = Map.of(
            "DepotSecondsFacteursJpa.retirer",
            "secret d'authentification, non clinique; le retrait est journalisé (RETIRER_LE_SECOND_FACTEUR)",
            "DepotQuestionsDeRecuperationJpa.enregistrer",
            "questions de récupération remplacées en bloc : une ancienne question ne doit pas survivre",
            "DepotQuestionsDeRecuperationJpa.retirer",
            "secret de récupération, non clinique; le retrait est journalisé",
            "DepotRolesDEtablissementJpa.retirer",
            "attribution de rôle, non clinique; l'acte est journalisé (ADMINISTRER_UN_ROLE)",
            "DepotModulesDuTenantJpa.enregistrer",
            "activations de modules réécrites entières, configuration de plateforme non clinique",
            "DepotConfigurationsDesModulesJpa.enregistrer",
            "réglages d'un module remplacés entiers, configuration de plateforme non clinique");

    /** Collection {@code orphanRemoval} (entité.champ) → motif. */
    private static final Map<String, String> ORPHELINS_ADMIS = Map.ofEntries(
            Map.entry("QuestionnaireBrouillonJpa.questions", "brouillon de questionnaire, non clinique"),
            Map.entry("QuestionnaireJpa.questions", "définition d'un instrument, non clinique"),
            Map.entry("ProtocoleBrouillonJpa.parametres", "brouillon de protocole, non clinique"),
            Map.entry("ProtocoleBrouillonJpa.regles", "brouillon de protocole, non clinique"),
            /*
             * Écart FONC-T02 connu, rendu visible plutôt que caché : le domaine ne retire aucune
             * transition ni aucun élément de synthèse (historique en ajout seul), mais l'adaptateur
             * reconstruit la collection à chaque enregistrement — les lignes sont effacées puis
             * réinsérées, contenu conservé, identifiants techniques renouvelés. À convertir en
             * ajout seul; la vérification interdit d'en ajouter d'autres.
             */
            Map.entry("AlerteJpa.transitions", "historique réécrit à l'identique (écart connu)"),
            Map.entry("EpisodeSuiviJpa.transitions", "historique réécrit à l'identique (écart connu)"),
            Map.entry("SyntheseCliniqueJpa.observations", "synthèse réécrite à l'identique (écart connu)"),
            Map.entry("SyntheseCliniqueJpa.pistes", "synthèse réécrite à l'identique (écart connu)"),
            Map.entry("SyntheseCliniqueJpa.recommandations", "synthèse réécrite à l'identique (écart connu)"));

    private static boolean estUneSuppression(JavaMethodCall appel) {
        String nom = appel.getTarget().getName();
        JavaClass cible = appel.getTargetOwner();
        return (nom.startsWith("delete") || nom.startsWith("remove"))
                && (cible.isAssignableTo(Repository.class) || cible.isAssignableTo(EntityManager.class));
    }

    private static Set<String> appelantsDeSuppressions() {
        return CLASSES.stream()
                .flatMap(classe -> classe.getMethodCallsFromSelf().stream())
                .filter(AucuneSuppressionPhysiqueArchitectureTest::estUneSuppression)
                .map(appel -> appel.getOriginOwner().getSimpleName() + "." + appel.getOrigin().getName())
                .collect(Collectors.toCollection(TreeSet::new));
    }

    @Test
    @DisplayName("aucun adaptateur n'appelle une suppression hors de la liste blanche motivée")
    void suppressionsAppelees() {
        Set<String> appelants = appelantsDeSuppressions();

        assertThat(appelants).as("suppression physique hors liste blanche — donnée clinique ?")
                .isSubsetOf(SUPPRESSIONS_ADMISES.keySet());
        assertThat(SUPPRESSIONS_ADMISES.keySet()).as("entrée de liste blanche devenue sans objet")
                .isSubsetOf(appelants);
    }

    @Test
    @DisplayName("une requête de suppression écrite à la main porte un nom en « delete », donc ses appelants sont vus")
    void requetesDeSuppressionNommees() {
        Set<String> masquees = CLASSES.stream()
                .filter(classe -> classe.isAssignableTo(Repository.class))
                .flatMap(classe -> classe.getMethods().stream())
                .filter(AucuneSuppressionPhysiqueArchitectureTest::estUneRequeteDeSuppression)
                .filter(methode -> !methode.getName().startsWith("delete"))
                .map(methode -> methode.getOwner().getSimpleName() + "." + methode.getName())
                .collect(Collectors.toCollection(TreeSet::new));

        assertThat(masquees).isEmpty();
    }

    private static boolean estUneRequeteDeSuppression(JavaMethod methode) {
        return methode.tryGetAnnotationOfType(Query.class)
                .map(requete -> requete.value().strip().toLowerCase(Locale.ROOT).startsWith("delete"))
                .orElse(false);
    }

    @Test
    @DisplayName("aucune collection n'efface ses orphelins hors de la liste blanche motivée")
    void orphelins() {
        Set<String> collections = CLASSES.stream()
                .flatMap(classe -> classe.getFields().stream())
                .filter(AucuneSuppressionPhysiqueArchitectureTest::effaceSesOrphelins)
                .map(champ -> champ.getOwner().getSimpleName() + "." + champ.getName())
                .collect(Collectors.toCollection(TreeSet::new));

        assertThat(collections).as("collection orphanRemoval hors liste blanche — donnée clinique ?")
                .isSubsetOf(ORPHELINS_ADMIS.keySet());
        assertThat(ORPHELINS_ADMIS.keySet()).as("entrée de liste blanche devenue sans objet")
                .isSubsetOf(collections);
    }

    private static boolean effaceSesOrphelins(JavaField champ) {
        return champ.tryGetAnnotationOfType(OneToMany.class).map(OneToMany::orphanRemoval).orElse(false);
    }
}
