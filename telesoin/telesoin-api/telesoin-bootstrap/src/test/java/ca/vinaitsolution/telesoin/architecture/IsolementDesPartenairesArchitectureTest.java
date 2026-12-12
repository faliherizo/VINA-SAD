package ca.vinaitsolution.telesoin.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.ConfigurationRoles;
import ca.vinaitsolution.telesoin.domain.identite.ModeleDeRole;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaFieldAccess;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Devis 8.3 (ADR-0047) — la séparation stricte des données des partenaires et le moindre privilège, en règles
 * vérifiées. Un compte partenaire ne voit que ce que ses mandats couvrent : ce titre d'accès est porté par deux
 * permissions seulement, et seules quelques classes nommées accordent quoi que ce soit au rôle « Partenaire ». Élargir
 * ce rôle, ou l'admettre dans un nouveau cas d'utilisation, fait échouer cet essai : la décision se prend alors ici, en
 * relecture, et non par accident.
 */
@DisplayName("Isolement des partenaires : moindre privilège et titre d'accès par mandat (critère 8.3)")
class IsolementDesPartenairesArchitectureTest {

    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .withImportOption(new SansArchivesDEssai())
            .importPackages("ca.vinaitsolution.telesoin");

    /**
     * Les seules classes qui nomment le rôle « Partenaire », et pourquoi; toute autre est une admission nouvelle à
     * justifier ici.
     */
    private static final Map<String, String> ADMISES = Map.ofEntries(
            Map.entry("ca.vinaitsolution.telesoin.application.partenaire.AccesAuxPartenaires",
                    "le portail : orientations et mandats du partenaire de la personne, rien d'autre"),
            Map.entry("ca.vinaitsolution.telesoin.application.servicerendu.ConfirmerLesServicesRendus",
                    "la confirmation d'un service rendu sous mandat (critère 8.5)"),
            Map.entry("ca.vinaitsolution.telesoin.application.servicerendu.AccesAuxServicesRendus",
                    "les occurrences que couvre un mandat de la personne, et elles seules"),
            Map.entry("ca.vinaitsolution.telesoin.application.partenaire.GererLeRepertoireDesPartenaires",
                    "le rattachement d'un compte partenaire exige qu'il porte ce rôle (aucun accès accordé)"),
            Map.entry("ca.vinaitsolution.telesoin.application.compte.ConsulterMonCompte",
                    "le libellé du rôle sur la fiche de son propre compte (aucun accès accordé)"),
            Map.entry("ca.vinaitsolution.telesoin.application.assistance.PoserUneQuestionDUsage",
                    "la façon de nommer la personne qui pose une question d'usage (aucun accès accordé)"),
            Map.entry("ca.vinaitsolution.telesoin.ConfigurationRoles",
                    "le modèle de rôle, vérifié ci-dessous"),
            Map.entry("ca.vinaitsolution.telesoin.ConfigurationNavigation",
                    "l'entrée « Portail partenaire » du menu"),
            Map.entry("ca.vinaitsolution.telesoin.domain.partage.Role",
                    "la déclaration du rôle"),
            Map.entry("ca.vinaitsolution.telesoin.application.clientexterne.AdministrerLesClientsExternes",
                    "un client de l'API externe n'emprunte qu'un compte au seul rôle partenaire (aucun accès accordé, ADR-0096)"),
            Map.entry("ca.vinaitsolution.telesoin.application.communication.echanges.AccesAuxEchanges",
                    "les groupes transverses où l'établissement invite la personne du partenaire, et eux seuls (ADR-0182)"),
            Map.entry("ca.vinaitsolution.telesoin.domain.identite.PolitiqueDAuthentification",
                    "imposer le second facteur à tout compte de partenaire, sans dispense (addenda no 3 Q16, ADR-0234; "
                    + "une exigence de plus, aucun accès accordé)"),
            Map.entry("ca.vinaitsolution.telesoin.application.identite.IntervenantsConnus",
                    "écarter les comptes de partenaire des intervenants proposés dès trois caractères (US-635, ADR-0239; "
                    + "une exclusion, aucun accès accordé)"),
            Map.entry("ca.vinaitsolution.telesoin.AdaptateursDeLaCompositionDesRoutes",
                    "reconnaître un prestataire externe pour l'écarter des routes si l'établissement le règle (ADR-0119, aucun accès accordé)"));

    @Test
    @DisplayName("le modèle « Partenaire » ne porte que le portail, la confirmation sous mandat et son profil")
    void moindrePrivilege() {
        ModeleDeRole partenaire = ConfigurationRoles.modeles().stream()
                .filter(modele -> modele.roleDeDepart() == Role.ROLE_TS_PARTENAIRE).findFirst().orElseThrow();

        assertThat(partenaire.permissions()).containsExactlyInAnyOrder("identite.profil.modifier",
                "partenaires.portail.utiliser", "services-rendus.services.confirmer-pour-un-partenaire");
    }

    @Test
    @DisplayName("seules les classes nommées, chacune pour une raison écrite, admettent le rôle « Partenaire »")
    void admissionsNommees() {
        Set<String> nommant = CLASSES.stream()
                .filter(classe -> classe.getFieldAccessesFromSelf().stream().anyMatch(
                        IsolementDesPartenairesArchitectureTest::nommeLeRolePartenaire)
                        || classe.getName().equals(Role.class.getName()))
                .map(classe -> classe.getName().replaceAll("\\$.*", ""))
                .collect(Collectors.toCollection(TreeSet::new));

        assertThat(nommant).as("classes qui nomment ROLE_TS_PARTENAIRE").isSubsetOf(ADMISES.keySet());
        assertThat(nommant).as("l'essai voit bien les accès au rôle").contains(
                "ca.vinaitsolution.telesoin.application.partenaire.AccesAuxPartenaires",
                "ca.vinaitsolution.telesoin.application.servicerendu.ConfirmerLesServicesRendus");
        assertThat(ADMISES.values()).allSatisfy(raison -> assertThat(raison).isNotBlank());
    }

    private static boolean nommeLeRolePartenaire(JavaFieldAccess acces) {
        return acces.getTarget().getOwner().isEquivalentTo(Role.class)
                && acces.getTarget().getName().equals(Role.ROLE_TS_PARTENAIRE.name());
    }

    /** Les appelants de chaque méthode de cette classe, par nom de méthode. */
    private static Map<String, Set<String>> appelants(Class<?> classe) {
        return CLASSES.get(classe).getMethodCallsToSelf().stream().collect(Collectors.groupingBy(
                appel -> appel.getTarget().getName(), Collectors.mapping(appel -> appel.getOriginOwner().getName()
                        .replaceAll("\\$.*", ""), Collectors.toCollection(TreeSet::new))));
    }

    @Test
    @DisplayName("addenda 1, Q18 : les lectures du plan sans droit de la personne ne s'ouvrent qu'après l'accès vérifié")
    void lecturesDuPortailGardees() {
        Map<String, Set<String>> duPort = appelants(
                ca.vinaitsolution.telesoin.domain.partenaire.PlansPourLesPartenaires.class);
        Map<String, Set<String>> duModuleDesPlans = appelants(
                ca.vinaitsolution.telesoin.application.plan.PlansOuvertsAuxPartenaires.class);

        // US-617 (ADR-0218) : l'avis d'un plan partagé modifié lit la version en vigueur après l'accès en vigueur et
        // le consentement vérifiés, et n'en garde que la date d'entrée en vigueur — aucun élément du plan.
        assertThat(duPort.getOrDefault("enVigueur", Set.of())).as("contenu du plan lu pour le portail")
                .containsExactlyInAnyOrder("ca.vinaitsolution.telesoin.application.partenaire.LireLesPlansPartages",
                        "ca.vinaitsolution.telesoin.application.partenaire.AvisDesPlansPartages");
        assertThat(duPort.getOrDefault("decrit", Set.of())).as("description du plan sans droit de la personne")
                .containsExactlyInAnyOrder("ca.vinaitsolution.telesoin.application.partenaire.LireLesPlansPartages",
                        "ca.vinaitsolution.telesoin.application.partenaire.PartenairesDesPlansAuDossier");
        assertThat(duModuleDesPlans.getOrDefault("pourLePortail", Set.of())).as("lecture du module des plans")
                .containsExactly("ca.vinaitsolution.telesoin.PlansDuDossierPourLesPartenaires");
    }

    @Test
    @DisplayName("US-617 : les sources d'avis lisent sans rien écrire, et seulement par les mandats ou les accès du partenaire")
    void sourcesDAvisEnLectureBornee() {
        Map<Class<?>, Set<String>> permis = Map.of(
                ca.vinaitsolution.telesoin.domain.demande.DepotDemandes.class, Set.of("historique"),
                ca.vinaitsolution.telesoin.domain.partenaire.DepotPartagesDePieces.class, Set.of("desMandats"),
                ca.vinaitsolution.telesoin.domain.partenaire.DepotPiecesDeposees.class, Set.of("desMandats"),
                ca.vinaitsolution.telesoin.domain.partenaire.DepotServicesDeclares.class, Set.of("desMandats"),
                ca.vinaitsolution.telesoin.domain.partenaire.DepotPlansPartages.class, Set.of("accesDuPartenaire"),
                ca.vinaitsolution.telesoin.domain.partenaire.PlansPourLesPartenaires.class, Set.of("enVigueur"));
        Set<JavaClass> sources = CLASSES.stream().filter(classe -> classe.isAssignableTo(
                        ca.vinaitsolution.telesoin.application.partenaire.SourceDesAvis.class) && !classe.isInterface())
                .collect(Collectors.toSet());

        assertThat(sources).as("les cinq sources inscrites").hasSize(5);
        assertThat(sources).allSatisfy(source -> source.getMethodCallsFromSelf().stream()
                .filter(appel -> permis.keySet().stream().anyMatch(port -> appel.getTargetOwner().isEquivalentTo(port)))
                .forEach(appel -> assertThat(permis.entrySet().stream()
                        .filter(port -> appel.getTargetOwner().isEquivalentTo(port.getKey())).findFirst().orElseThrow()
                        .getValue()).as(source.getSimpleName() + " → " + appel.getTarget().getFullName())
                        .contains(appel.getTarget().getName())));
    }

    @Test
    @DisplayName("addenda 1, Q18 : le portail lit le plan sans jamais l'écrire — ni plan, ni nomination, ni accès")
    void portailEnLectureSeule() {
        Set<String> gestes = CLASSES.get(ca.vinaitsolution.telesoin.application.partenaire.LireLesPlansPartages.class)
                .getMethodCallsFromSelf().stream()
                .filter(appel -> appel.getTargetOwner().isEquivalentTo(
                        ca.vinaitsolution.telesoin.domain.partenaire.DepotPlansPartages.class))
                .map(appel -> appel.getTarget().getName()).collect(Collectors.toCollection(TreeSet::new));
        boolean ecritUnPlan = CLASSES.get(ca.vinaitsolution.telesoin.application.partenaire.LireLesPlansPartages.class)
                .getDirectDependenciesFromSelf().stream()
                .anyMatch(dependance -> dependance.getTargetClass().getPackageName()
                        .startsWith("ca.vinaitsolution.telesoin.domain.plan")
                        || dependance.getTargetClass().getPackageName()
                        .startsWith("ca.vinaitsolution.telesoin.application.plan"));

        assertThat(gestes).as("seule la trace de la lecture s'écrit").containsExactlyInAnyOrder("acces",
                "accesDuPartenaire", "nomination", "consigner");
        assertThat(ecritUnPlan).as("le portail ne touche pas au module des plans").isFalse();
    }
}
