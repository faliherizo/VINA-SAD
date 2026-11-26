package ca.vinaitsolution.telesoin.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.ConfigurationRoles;
import ca.vinaitsolution.telesoin.domain.identite.ModeleDeRole;
import ca.vinaitsolution.telesoin.domain.partage.Role;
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
}
