package ca.vinaitsolution.telesoin.application.plateforme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationInvalide;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotConfigurationsDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.time.Instant;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Configurer un module pour un établissement (DYN-SA-05)")
class ConfigurerUnModuleTest {

    private static final IdentifiantEtablissement GIM = new IdentifiantEtablissement("SQ-GIM");
    private static final CatalogueDesModules CATALOGUE = CatalogueDesModules.constituer(List.of(
            DescripteurDeModule.declarer("rapports", "1", Set.of(), Set.of("rapport"), false)
                    .avecConfiguration(ChampDeConfiguration.entier("periodeJours", 7, 366, 30))));

    /** Double fidèle au port : la saisie est rendue telle qu'enregistrée. */
    private final Map<String, Map<String, String>> lignes = new HashMap<>();
    private final DepotConfigurationsDesModules depot = new DepotConfigurationsDesModules() {
        @Override
        public Map<String, String> saisieDe(IdentifiantEtablissement etablissement, CleDeModule module) {
            return lignes.getOrDefault(etablissement.code() + "/" + module.valeur(), Map.of());
        }

        @Override
        public void enregistrer(IdentifiantEtablissement etablissement, ConfigurationDeModule configuration) {
            lignes.put(etablissement.code() + "/" + configuration.module().valeur(), configuration.valeurs());
        }
    };
    private final DepotsEnMemoire.Etablissements etablissements = new DepotsEnMemoire.Etablissements();
    private final ConfigurerUnModule configurer = new ConfigurerUnModule(etablissements, CATALOGUE, depot);

    {
        etablissements.enregistrer(Etablissement.inscrire(GIM, "Gaspésie", "exploitation", Instant.EPOCH));
    }

    private static ContexteAutorisation en(Role role) {
        return new ContexteAutorisation("essai", IdentifiantEtablissement.capitaleNationale(), Set.of(),
                EnumSet.of(role));
    }

    @Test
    @DisplayName("sans saisie, le défaut est en vigueur; la vue décrit le champ pour le formulaire")
    void defaut() {
        ConfigurerUnModule.VueConfiguration vue = configurer.consulter(en(Role.ROLE_TS_SUPER_ADMIN), "SQ-GIM", "rapports");

        assertThat(vue.module()).isEqualTo("rapports");
        assertThat(vue.valeurs()).containsEntry("periodeJours", "30");
        assertThat(vue.champs()).containsExactly(
                new VueChamp("periodeJours", "integer", true, "30", 7L, 366L, List.of()));
    }

    @Test
    @DisplayName("enregistre une saisie valide, que les cas d'utilisation lisent ensuite")
    void enregistre() {
        configurer.configurer(en(Role.ROLE_TS_SUPER_ADMIN), "SQ-GIM", "rapports", Map.of("periodeJours", "90"));

        assertThat(configurer.enVigueur(GIM, new CleDeModule("rapports")).entier("periodeJours")).isEqualTo(90);
        assertThat(configurer.consulter(en(Role.ROLE_TS_SUPER_ADMIN), "SQ-GIM", "rapports").valeurs())
                .containsEntry("periodeJours", "90");
    }

    @Test
    @DisplayName("refuse sans rien écrire : hors bornes, réglage inconnu, module ou établissement inconnu, autre rôle")
    void refus() {
        ContexteAutorisation exploitant = en(Role.ROLE_TS_SUPER_ADMIN);
        assertThatThrownBy(() -> configurer.configurer(exploitant, "SQ-GIM", "rapports", Map.of("periodeJours", "400")))
                .isInstanceOf(ConfigurationInvalide.class);
        assertThatThrownBy(() -> configurer.configurer(exploitant, "SQ-GIM", "rapports", Map.of("x", "1")))
                .isInstanceOf(ConfigurationInvalide.class);
        assertThatThrownBy(() -> configurer.consulter(exploitant, "SQ-GIM", "inconnu"))
                .isInstanceOf(RessourceIntrouvable.class).hasMessageContaining("inconnu");
        assertThatThrownBy(() -> configurer.consulter(exploitant, "SQ-XX", "rapports"))
                .isInstanceOf(RessourceIntrouvable.class).hasMessageContaining("SQ-XX");
        assertThatThrownBy(() -> configurer.consulter(en(Role.ROLE_TS_ADMINISTRATION), "SQ-GIM", "rapports"))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> configurer.configurer(en(Role.ROLE_TS_PILOTAGE), "SQ-GIM", "rapports", Map.of()))
                .isInstanceOf(AccesRefuse.class);
        assertThat(lignes).isEmpty();
    }
}
