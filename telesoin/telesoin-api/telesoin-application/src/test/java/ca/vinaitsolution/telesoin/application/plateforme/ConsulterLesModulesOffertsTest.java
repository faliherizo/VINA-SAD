package ca.vinaitsolution.telesoin.application.plateforme;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.ReglagesDesModulesEnMemoire;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ModulesDuTenant;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Modules offerts à l'établissement (FONC-T06)")
class ConsulterLesModulesOffertsTest {

    /** 23 h 30 à Québec le 16 : déjà le 17 en UTC. L'offre raisonne en date locale, comme la garde. */
    private static final Clock HORLOGE =
            Clock.fixed(Instant.parse("2027-03-17T03:30:00Z"), ZoneId.of("America/Toronto"));
    private static final IdentifiantEtablissement GIM = new IdentifiantEtablissement("SQ-GIM");
    private static final IdentifiantEtablissement VOISIN = new IdentifiantEtablissement("SQ-BSL");

    private static final CatalogueDesModules CATALOGUE = CatalogueDesModules.constituer(List.of(
            DescripteurDeModule.declarer("plateforme", "1", Set.of(), Set.of("plateforme"), true),
            DescripteurDeModule.declarer("education", "1", Set.of("plateforme"), Set.of("education"), false),
            DescripteurDeModule.declarer("communication", "1", Set.of("plateforme"), Set.of("communication"),
                    false).avecFonctionnalites("messagerieUsager")));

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
    private final ReglagesDesModulesEnMemoire reglages = new ReglagesDesModulesEnMemoire();
    private final ConsulterLesModulesOfferts consulter = new ConsulterLesModulesOfferts(CATALOGUE, depot, vise -> HORLOGE,
            new GardeDesFonctionnalites(new GardeDesModules(CATALOGUE, depot, vise -> HORLOGE), CATALOGUE, reglages));

    private static ContexteAutorisation de(IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation("essai", etablissement, Set.of(), EnumSet.of(Role.ROLE_TS_USAGER));
    }

    private void activer(IdentifiantEtablissement etablissement, String module, String jour) {
        depot.enregistrer(depot.de(etablissement)
                .activer(new CleDeModule(module), LocalDate.parse(jour), CATALOGUE));
    }

    @Test
    @DisplayName("sans module activé, seul le socle est offert")
    void socleSeul() {
        assertThat(consulter.executer(de(GIM))).containsExactly("plateforme");
    }

    @Test
    @DisplayName("un module actif ce jour-là, en date de Québec, est offert; celui de demain pas encore")
    void selonLaDateLocale() {
        activer(GIM, "education", "2027-03-16");
        activer(GIM, "communication", "2027-03-17");

        assertThat(consulter.executer(de(GIM))).containsExactly("education", "plateforme");
    }

    @Test
    @DisplayName("chacun ne lit que l'offre de son établissement")
    void cloisonne() {
        activer(VOISIN, "communication", "2027-03-01");

        assertThat(consulter.executer(de(GIM))).containsExactly("plateforme");
        assertThat(consulter.executer(de(VOISIN)))
                .containsExactly("communication", "communication.messagerieUsager", "plateforme");
    }

    @Test
    @DisplayName("US-567 : une fonctionnalité retirée par l'exploitation quitte l'offre; son module y reste")
    void fonctionnaliteRetiree() {
        activer(GIM, "communication", "2027-03-01");
        activer(VOISIN, "communication", "2027-03-01");
        reglages.enregistrer(GIM, new ConfigurationDeModule(new CleDeModule("communication"),
                new TreeMap<>(Map.of("fonctionnaliteMessagerieUsager", "false"))),
                new SignatureDeVersion("exploitation", Instant.parse("2027-03-01T12:00:00Z")));

        assertThat(consulter.executer(de(GIM))).containsExactly("communication", "plateforme");
        assertThat(consulter.executer(de(VOISIN))).contains("communication.messagerieUsager");
    }
}
