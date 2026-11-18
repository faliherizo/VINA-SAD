package ca.vinaitsolution.telesoin.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.ConfigurationModules;
import ca.vinaitsolution.telesoin.ConfigurationNavigation;
import ca.vinaitsolution.telesoin.ConfigurationRoles;
import ca.vinaitsolution.telesoin.domain.identite.ModeleDeRole;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.EcranDeNavigation;
import ca.vinaitsolution.telesoin.domain.plateforme.PlanDeNavigation;
import ca.vinaitsolution.telesoin.domain.plateforme.Surface;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * DYN-09, incrément 2 — un écran ouvert par permission garde, pour les rôles de départ, le menu
 * d'avant : les modèles qui portent l'une de ses permissions sont exactement ses rôles. Un modèle en
 * plus montrerait l'écran à qui ne le voyait pas; un modèle en moins le cacherait à qui le voyait.
 */
@DisplayName("Navigation par permission (DYN-09)")
class NavigationParPermissionTest {

    private static final IdentifiantEtablissement CAPITALE = new IdentifiantEtablissement("SQ-CN");

    private static List<DescripteurDeModule> declarations() throws Exception {
        ConfigurationModules configuration = new ConfigurationModules();
        List<DescripteurDeModule> declarations = new ArrayList<>();
        for (Method methode : ConfigurationModules.class.getMethods()) {
            if (methode.getReturnType() == DescripteurDeModule.class && methode.getParameterCount() == 0) {
                declarations.add((DescripteurDeModule) methode.invoke(configuration));
            }
        }
        return declarations;
    }

    private static PlanDeNavigation plan(List<DescripteurDeModule> declarations) {
        return new ConfigurationNavigation().planDeNavigation(CatalogueDesModules.constituer(declarations));
    }

    private static List<EcranDeNavigation> ecransParPermission(PlanDeNavigation plan) {
        List<EcranDeNavigation> ecrans = new ArrayList<>();
        for (Surface surface : Surface.values()) {
            plan.ouverts(surface, EnumSet.allOf(Role.class), module -> true).stream()
                    .filter(ecran -> !ecran.permissions().isEmpty())
                    .forEach(ecrans::add);
        }
        return ecrans;
    }

    @Test
    @DisplayName("les modèles qui portent les permissions d'un écran sont exactement ses rôles")
    void equivalence() throws Exception {
        List<EcranDeNavigation> ecrans = ecransParPermission(plan(declarations()));

        assertThat(ecrans).as("écrans ouverts par permission").hasSizeGreaterThanOrEqualTo(10);
        for (EcranDeNavigation ecran : ecrans) {
            Set<Role> modeles = ConfigurationRoles.modeles().stream()
                    .filter(modele -> modele.permissions().stream().anyMatch(ecran.permissions()::contains))
                    .map(ModeleDeRole::roleDeDepart)
                    .collect(Collectors.toCollection(() -> EnumSet.noneOf(Role.class)));
            assertThat(modeles).as(ecran.chemin()).isEqualTo(ecran.roles());
        }
    }

    @Test
    @DisplayName("toute permission d'un écran est déclarée par le module de l'écran")
    void declarees() throws Exception {
        List<DescripteurDeModule> declarations = declarations();
        for (EcranDeNavigation ecran : ecransParPermission(plan(declarations))) {
            Set<String> duModule = declarations.stream()
                    .filter(module -> module.cle().equals(ecran.module()))
                    .flatMap(module -> module.permissions().stream())
                    .collect(Collectors.toSet());
            assertThat(duModule).as(ecran.chemin()).containsAll(ecran.permissions());
        }
    }

    @Test
    @DisplayName("un rôle personnalisé voit l'écran de sa seule permission, et ne le voit plus sans elle")
    void rolePersonnalise() throws Exception {
        PlanDeNavigation plan = plan(declarations());
        List<EcranDeNavigation> ecrans = ecransParPermission(plan);
        ContexteAutorisation sansRoleUtile = new ContexteAutorisation("p", CAPITALE, Set.of(),
                Set.of(Role.ROLE_TS_PROCHE));

        assertThat(ecrans).extracting(EcranDeNavigation::chemin)
                .contains("/utilisation", "/rapports", "/console-objets", "taches", "messages", "compte");
        for (EcranDeNavigation ecran : ecrans) {
            for (String permission : ecran.permissions()) {
                assertThat(plan.ouverts(ecran.surface(), sansRoleUtile.avecPermissions(Set.of(permission)),
                        module -> true)).as("%s par %s", ecran.chemin(), permission).contains(ecran);
            }
            assertThat(plan.ouverts(ecran.surface(), sansRoleUtile.avecPermissions(Set.of("identite.profil.modifier")),
                    module -> true)).as("%s sans sa permission", ecran.chemin()).doesNotContain(ecran);
        }
    }

    @Test
    @DisplayName("chaque rôle de départ, ses permissions résolues, voit exactement les écrans de ses rôles")
    void memeMenuPourLesRolesDeDepart() throws Exception {
        PlanDeNavigation plan = plan(declarations());
        for (ModeleDeRole modele : ConfigurationRoles.modeles()) {
            ContexteAutorisation parRole = new ContexteAutorisation("p", CAPITALE, Set.of(),
                    Set.of(modele.roleDeDepart()));
            ContexteAutorisation resolu = parRole.avecPermissions(modele.permissions());
            for (Surface surface : Surface.values()) {
                assertThat(plan.ouverts(surface, resolu, module -> true))
                        .as("%s — %s", modele.code(), surface)
                        .isEqualTo(plan.ouverts(surface, parRole.roles(), module -> true));
            }
        }
    }
}
