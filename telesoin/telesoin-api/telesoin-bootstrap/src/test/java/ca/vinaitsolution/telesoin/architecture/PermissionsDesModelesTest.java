package ca.vinaitsolution.telesoin.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.ConfigurationModules;
import ca.vinaitsolution.telesoin.ConfigurationRoles;
import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.identite.ModeleDeRole;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * DYN-04, FONC-T01 (ADR-0007) — la migration des rôles codés vers les permissions garde le
 * comportement constant.
 *
 * <p>Chaque vérification {@code exigerPermission("p", Role.A, Role.B)} cite les rôles de départ qui
 * décident quand les permissions ne sont pas résolues. Pour que la décision ne change pas une fois
 * résolues, les modèles de rôles qui contiennent {@code p} doivent être <em>exactement</em> ceux de
 * {@code A} et {@code B} : un modèle en plus ouvrirait la fonction à qui ne l'avait pas, un modèle
 * en moins la fermerait à qui l'avait.
 */
@DisplayName("Permissions et modèles de rôles (DYN-04)")
class PermissionsDesModelesTest {

    private static final Path APPLICATION = Path.of("..", "telesoin-application", "src", "main", "java");
    private static final Pattern VERIFICATION = Pattern.compile(
            "(?:exigerPermission|possedePermission)\\(\\s*\"([a-z0-9.-]+)\"((?:\\s*,\\s*Role\\.[A-Z_]+)*)\\s*\\)");
    private static final Pattern ROLE = Pattern.compile("Role\\.([A-Z_]+)");
    private static final Pattern ANCIENNE_VERIFICATION = Pattern.compile("exigerUnDes\\(([^;]*?)\\);", Pattern.DOTALL);

    /**
     * Vérifications par rôle d'établissement restantes; ne fait que baisser à mesure que les cas
     * d'utilisation migrent. Celles qui ne citent que le super-administrateur ne comptent pas : il
     * est hors du catalogue des rôles d'établissement (ADR-0007), et ses fonctions n'ont pas vocation
     * à devenir des permissions.
     */
    private static final int PLAFOND_DES_VERIFICATIONS_PAR_ROLE = 0;

    /**
     * Ce qui reste du rôle codé dans la couche application ne décide pas d'un droit mais
     * <em>qualifie la personne</em> au regard de l'usager visé : l'usager lui-même, son proche, son
     * milieu de vie, un professionnel — ou l'exploitation, hors catalogue. Aucune permission ne
     * peut dire « c'est mon propre dossier »; ces lectures ne font donc que baisser, à mesure que la
     * relation à l'usager sera portée par l'attribution (portée « relation de soins », ADR-0007).
     */
    private static final Pattern QUALITE_DE_LA_PERSONNE = Pattern.compile("possede(?:UnDes)?\\(\\s*Role\\.");
    private static final int PLAFOND_DES_QUALITES_PAR_ROLE = 23;

    private record Verification(String fichier, String permission, Set<Role> roles) {
    }

    private static List<String> sources() throws IOException {
        List<String> contenus = new ArrayList<>();
        try (Stream<Path> fichiers = Files.walk(APPLICATION)) {
            for (Path fichier : fichiers.filter(chemin -> chemin.toString().endsWith(".java")).toList()) {
                contenus.add(fichier.getFileName() + "\n" + Files.readString(fichier));
            }
        }
        return contenus;
    }

    private static List<Verification> verifications() throws IOException {
        List<Verification> trouvees = new ArrayList<>();
        for (String source : sources()) {
            Matcher appel = VERIFICATION.matcher(source);
            while (appel.find()) {
                Set<Role> roles = EnumSet.noneOf(Role.class);
                Matcher role = ROLE.matcher(appel.group(2));
                while (role.find()) {
                    roles.add(Role.valueOf(role.group(1)));
                }
                trouvees.add(new Verification(source.substring(0, source.indexOf('\n')), appel.group(1), roles));
            }
        }
        return trouvees;
    }

    private static Set<String> permissionsDeclarees() throws Exception {
        ConfigurationModules configuration = new ConfigurationModules();
        Set<String> declarees = new TreeSet<>();
        for (Method methode : ConfigurationModules.class.getMethods()) {
            if (methode.getReturnType() == DescripteurDeModule.class && methode.getParameterCount() == 0) {
                declarees.addAll(((DescripteurDeModule) methode.invoke(configuration)).permissions());
            }
        }
        return declarees;
    }

    @Test
    @DisplayName("les rôles de départ cités par chaque vérification sont exactement ceux dont le modèle a la permission")
    void equivalence() throws IOException {
        List<Verification> verifications = verifications();
        List<ModeleDeRole> modeles = ConfigurationRoles.modeles();

        assertThat(verifications).as("vérifications par permission lues").hasSizeGreaterThanOrEqualTo(3);
        for (Verification verification : verifications) {
            Set<Role> modelesQuiLaContiennent = modeles.stream()
                    .filter(modele -> modele.permissions().contains(verification.permission()))
                    .map(ModeleDeRole::roleDeDepart)
                    .collect(Collectors.toCollection(() -> EnumSet.noneOf(Role.class)));
            assertThat(modelesQuiLaContiennent)
                    .as("%s — « %s »", verification.fichier(), verification.permission())
                    .isEqualTo(verification.roles());
        }
    }

    /**
     * FONC-T01 — le titre professionnel d'accès au dossier se décide par permission pour chaque
     * action : lire le dossier et les synthèses, et les quatre actes de soin (écrire au dossier,
     * participer à un appel, saisir une mesure pour autrui, demander une synthèse). La règle vit dans
     * le domaine, hors de la couche que lit {@link #equivalence()} : elle déclare ses rôles de
     * départ, vérifiés ici de la même façon.
     */
    @Test
    @DisplayName("l'accès au dossier qualifié par permission cite exactement les rôles de départ dont le modèle l'a")
    void accesAuDossier() throws Exception {
        Set<String> declarees = permissionsDeclarees();
        int parPermission = 0;
        for (AccesAuDossier.Action action : AccesAuDossier.Action.values()) {
            String permission = action.permission();
            Set<Role> modelesQuiLaContiennent = ConfigurationRoles.modeles().stream()
                    .filter(modele -> modele.permissions().contains(permission))
                    .map(ModeleDeRole::roleDeDepart)
                    .collect(Collectors.toCollection(() -> EnumSet.noneOf(Role.class)));
            assertThat(modelesQuiLaContiennent).as("AccesAuDossier.%s — « %s »", action, permission)
                    .isEqualTo(action.professionnels());
            assertThat(declarees).contains(permission);
            parPermission++;
        }
        assertThat(parPermission).as("actions décidées par permission").isEqualTo(6);
    }

    @Test
    @DisplayName("toute permission vérifiée ou accordée par un modèle est déclarée par un module")
    void declarees() throws Exception {
        Set<String> declarees = permissionsDeclarees();
        for (Verification verification : verifications()) {
            assertThat(declarees).as(verification.fichier()).contains(verification.permission());
        }
        for (ModeleDeRole modele : ConfigurationRoles.modeles()) {
            assertThat(declarees).as("modèle %s", modele.code()).containsAll(modele.permissions());
        }
    }

    @Test
    @DisplayName("les vérifications par rôle codé ne font que diminuer")
    void cliquet() throws IOException {
        long restantes = 0;
        for (String source : sources()) {
            restantes += ANCIENNE_VERIFICATION.matcher(source).results()
                    .filter(appel -> !appel.group(1).strip().equals("Role.ROLE_TS_SUPER_ADMIN"))
                    .count();
        }
        assertThat(restantes).as("appels à exigerUnDes dans la couche application")
                .isLessThanOrEqualTo(PLAFOND_DES_VERIFICATIONS_PAR_ROLE);
    }

    @Test
    @DisplayName("les lectures du rôle codé qui qualifient la personne ne font que diminuer")
    void cliquetDesQualites() throws IOException {
        long restantes = 0;
        for (String source : sources()) {
            restantes += QUALITE_DE_LA_PERSONNE.matcher(source).results().count();
        }
        assertThat(restantes).as("appels à possede(Role…) / possedeUnDes(Role…) dans la couche application")
                .isLessThanOrEqualTo(PLAFOND_DES_QUALITES_PAR_ROLE);
    }
}
