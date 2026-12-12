package ca.vinaitsolution.telesoin.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.identite.GererLesComptes;
import ca.vinaitsolution.telesoin.application.usager.OuvrirLeCompteInvite;
import ca.vinaitsolution.telesoin.domain.identite.CompteDUsagerParInvitation;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.partage.Role;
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
 * US-641 (ADR-0244) — aucune ouverture de compte d'usager hors du cas d'activation de son invitation.
 *
 * <p>Le compte d'un usager n'a de sens que rattaché à sa fiche, et seule l'activation d'une invitation émise depuis le
 * dossier la connaît. Les seules classes qui ouvrent un compte sont donc nommées ici, chacune avec les rôles qu'elle
 * accorde : ajouter une voie d'ouverture fait échouer cet essai, et la décision se prend en relecture. Le cas
 * d'activation (US-643, {@code OuvrirLeCompteInvite}) s'y inscrit, seul admis à accorder le rôle d'usager.
 */
@DisplayName("Ouverture des comptes : aucun compte d'usager hors de l'activation d'une invitation (US-641)")
class OuvertureDesComptesArchitectureTest {

    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .withImportOption(new SansArchivesDEssai())
            .importPackages("ca.vinaitsolution.telesoin");

    /** Les seules classes qui appellent {@code CompteUtilisateur.ouvrir}, et ce qu'elles ouvrent. */
    private static final Map<String, String> OUVREURS = Map.of(
            GererLesComptes.class.getName(),
            "l'écran des comptes de l'établissement; le rôle d'usager y est refusé (CompteDUsagerParInvitation)",
            "ca.vinaitsolution.telesoin.application.identite.OuvrirUnAdministrateurDEtablissement",
            "le premier compte d'administration d'un établissement, au seul rôle d'administration",
            "ca.vinaitsolution.telesoin.application.identite.AmorcerLeCompteDExploitation",
            "le compte d'exploitation de la plateforme (ADR-0053), au seul rôle d'exploitant",
            OuvrirLeCompteInvite.class.getName(),
            "l'activation d'une invitation au portail (US-643, ADR-0244) : seule voie du compte d'usager, rattaché à sa "
                    + "fiche, et du compte de proche, lié par le consentement de l'usager");

    /** Le seul ouvreur admis à nommer le rôle d'usager : celui qui connaît la fiche par l'invitation. */
    private static final String SEUL_A_ACCORDER_LE_ROLE_D_USAGER = OuvrirLeCompteInvite.class.getName();

    @Test
    @DisplayName("seules les classes nommées, chacune pour une raison écrite, ouvrent un compte")
    void ouvreursNommes() {
        Set<String> ouvreurs = CLASSES.get(CompteUtilisateur.class).getMethodCallsToSelf().stream()
                .filter(appel -> appel.getTarget().getName().equals("ouvrir"))
                .map(appel -> appel.getOriginOwner().getName().replaceAll("\\$.*", ""))
                .filter(origine -> !origine.equals(CompteUtilisateur.class.getName()))
                .collect(Collectors.toCollection(TreeSet::new));

        assertThat(ouvreurs).as("classes qui ouvrent un compte").containsExactlyInAnyOrderElementsOf(OUVREURS.keySet());
        assertThat(OUVREURS.values()).allSatisfy(raison -> assertThat(raison).isNotBlank());
    }

    @Test
    @DisplayName("seule l'activation nomme le rôle d'usager, et l'écran des comptes porte son refus")
    void aucunOuvreurNAccordeLeRoleDUsager() {
        assertThat(CLASSES.get(SEUL_A_ACCORDER_LE_ROLE_D_USAGER).getFieldAccessesFromSelf())
                .as("l'activation accorde le rôle d'usager")
                .anyMatch(acces -> acces.getTarget().getName().equals(Role.ROLE_TS_USAGER.name()));
        for (String ouvreur : OUVREURS.keySet()) {
            if (ouvreur.equals(SEUL_A_ACCORDER_LE_ROLE_D_USAGER)) {
                continue;
            }
            JavaClass classe = CLASSES.get(ouvreur);
            assertThat(classe.getFieldAccessesFromSelf()).as(ouvreur + " nomme ROLE_TS_USAGER")
                    .noneMatch(acces -> acces.getTarget().getOwner().isEquivalentTo(Role.class)
                            && acces.getTarget().getName().equals(Role.ROLE_TS_USAGER.name()));
        }
        assertThat(CLASSES.get(GererLesComptes.class).getConstructorCallsFromSelf())
                .as("l'écran des comptes refuse le rôle d'usager")
                .anyMatch(appel -> appel.getTargetOwner().isEquivalentTo(CompteDUsagerParInvitation.class));
    }
}
