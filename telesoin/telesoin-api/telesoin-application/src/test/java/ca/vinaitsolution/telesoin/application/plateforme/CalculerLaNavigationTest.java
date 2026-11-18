package ca.vinaitsolution.telesoin.application.plateforme;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.EcranDeNavigation;
import ca.vinaitsolution.telesoin.domain.plateforme.ModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.plateforme.PlanDeNavigation;
import ca.vinaitsolution.telesoin.domain.plateforme.Surface;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Navigation calculée par le serveur (US-105)")
class CalculerLaNavigationTest {

    /** 23 h 30 à Québec le 16 : déjà le 17 en UTC. Le menu raisonne en date locale. */
    private static final Clock HORLOGE =
            Clock.fixed(Instant.parse("2027-03-17T03:30:00Z"), ZoneId.of("America/Toronto"));
    private static final IdentifiantEtablissement GIM = new IdentifiantEtablissement("SQ-GIM");

    private static final CatalogueDesModules CATALOGUE = CatalogueDesModules.constituer(List.of(
            DescripteurDeModule.declarer("plateforme", "1", Set.of(), Set.of("plateforme"), true),
            DescripteurDeModule.declarer("education", "1", Set.of("plateforme"), Set.of("education"), false)));

    private static final PlanDeNavigation PLAN = PlanDeNavigation.constituer(CATALOGUE, List.of(
            EcranDeNavigation.web("/journal", "plateforme", Role.ROLE_TS_PILOTAGE),
            EcranDeNavigation.web("/fiches", "education", Role.ROLE_TS_PILOTAGE),
            EcranDeNavigation.mobile("fiches", "education", Role.ROLE_TS_USAGER)));

    private final Map<IdentifiantEtablissement, ModulesDuTenant> etats = new HashMap<>();
    private final DepotModulesDuTenant depot = new DepotModulesDuTenant() {
        @Override
        public ModulesDuTenant de(IdentifiantEtablissement etablissement) {
            return etats.getOrDefault(etablissement, ModulesDuTenant.aucun(etablissement));
        }

        @Override
        public void enregistrer(ModulesDuTenant modules) {
            etats.put(modules.etablissement(), modules);
        }
    };
    private final CalculerLaNavigation calculer =
            new CalculerLaNavigation(PLAN, CATALOGUE, depot, vise -> HORLOGE);

    private static ContexteAutorisation en(Role role) {
        return new ContexteAutorisation("essai", GIM, Set.of(), EnumSet.of(role));
    }

    private void activerEducationLe(String jour) {
        depot.enregistrer(ModulesDuTenant.aucun(GIM)
                .activer(new CleDeModule("education"), LocalDate.parse(jour), CATALOGUE));
    }

    @Test
    @DisplayName("sans module actif, seuls les écrans socles sont proposés")
    void socleSeul() {
        assertThat(calculer.executer(en(Role.ROLE_TS_PILOTAGE), Surface.WEB))
                .containsExactly(new CalculerLaNavigation.VueEcran("/journal", "plateforme"));
        assertThat(calculer.executer(en(Role.ROLE_TS_USAGER), Surface.MOBILE)).isEmpty();
    }

    @Test
    @DisplayName("un module actif ce jour-là, en date de Québec, ouvre ses écrans")
    void moduleActif() {
        activerEducationLe("2027-03-16");
        assertThat(calculer.executer(en(Role.ROLE_TS_PILOTAGE), Surface.WEB))
                .extracting(CalculerLaNavigation.VueEcran::chemin)
                .containsExactly("/journal", "/fiches");
        assertThat(calculer.executer(en(Role.ROLE_TS_USAGER), Surface.MOBILE))
                .containsExactly(new CalculerLaNavigation.VueEcran("fiches", "education"));
    }

    @Test
    @DisplayName("un module qui ne s'ouvre que demain, à Québec, n'est pas encore dans le menu")
    void activationFuture() {
        activerEducationLe("2027-03-17");
        assertThat(calculer.executer(en(Role.ROLE_TS_PILOTAGE), Surface.WEB))
                .extracting(CalculerLaNavigation.VueEcran::chemin)
                .containsExactly("/journal");
    }
}
