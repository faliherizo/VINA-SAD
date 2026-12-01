package ca.vinaitsolution.telesoin.application.plateforme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationInvalide;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotConfigurationsDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.VersionDeReglages;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Configurer un module pour un établissement (DYN-SA-05)")
class ConfigurerUnModuleTest {

    private static final IdentifiantEtablissement GIM = new IdentifiantEtablissement("SQ-GIM");
    private static final CatalogueDesModules CATALOGUE = CatalogueDesModules.constituer(List.of(
            DescripteurDeModule.declarer("rapports", "1", Set.of(), Set.of("rapport"), false)
                    .avecConfiguration(ChampDeConfiguration.entier("periodeJours", 7, 366, 30))
                    .avecFonctionnalites("utilisation", "parc")));

    private static final Clock HORLOGE = Clock.fixed(Instant.parse("2026-11-17T15:00:00Z"), ZoneOffset.UTC);

    /** Double fidèle au port : la saisie est rendue telle qu'enregistrée; une version par changement. */
    private final Map<String, Map<String, String>> lignes = new HashMap<>();
    private final Map<String, List<VersionDeReglages>> versions = new HashMap<>();
    private final DepotConfigurationsDesModules depot = new DepotConfigurationsDesModules() {
        @Override
        public Map<String, String> saisieDe(IdentifiantEtablissement etablissement, CleDeModule module) {
            return lignes.getOrDefault(etablissement.code() + "/" + module.valeur(), Map.of());
        }

        @Override
        public void enregistrer(IdentifiantEtablissement etablissement, ConfigurationDeModule configuration,
                                SignatureDeVersion signature) {
            String cle = etablissement.code() + "/" + configuration.module().valeur();
            lignes.put(cle, configuration.valeurs());
            List<VersionDeReglages> publiees = versions.computeIfAbsent(cle, inutile -> new ArrayList<>());
            VersionDeReglages derniere = publiees.isEmpty() ? null : publiees.getLast();
            if (derniere == null || !derniere.decrit(configuration)) {
                publiees.add(VersionDeReglages.publier(configuration, derniere, signature));
            }
        }

        @Override
        public List<VersionDeReglages> versions(IdentifiantEtablissement etablissement, CleDeModule module) {
            return List.copyOf(versions.getOrDefault(etablissement.code() + "/" + module.valeur(), List.of()));
        }
    };
    private final DepotsEnMemoire.Etablissements etablissements = new DepotsEnMemoire.Etablissements();
    private final ConfigurerUnModule configurer = new ConfigurerUnModule(etablissements, CATALOGUE, depot, HORLOGE,
            cle -> "fonctionnalite.rapports.utilisation.libelle".equals(cle)
                    ? Optional.of("Rapport : utilisation de la plateforme") : Optional.empty());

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
                new VueChamp("periodeJours", "integer", true, "30", 7L, 366L, List.of(), "periodeJours"),
                new VueChamp("fonctionnaliteUtilisation", "boolean", true, "true", null, null, List.of(),
                        "Rapport : utilisation de la plateforme"),
                new VueChamp("fonctionnaliteParc", "boolean", true, "true", null, null, List.of(), "rapports.parc"));
        assertThat(vue.valeurs()).as("US-567 : une fonctionnalité est offerte tant que l'exploitation ne la retire pas")
                .containsEntry("fonctionnaliteUtilisation", "true");
        assertThat(vue.historique()).as("rien de publié tant que rien n'est enregistré").isEmpty();
    }

    @Test
    @DisplayName("FONC-T05 : chaque changement publie une version signée; un enregistrement identique n'en publie pas")
    void versions() {
        ContexteAutorisation exploitant = en(Role.ROLE_TS_SUPER_ADMIN);
        configurer.configurer(exploitant, "SQ-GIM", "rapports", Map.of("periodeJours", "90"));
        configurer.configurer(exploitant, "SQ-GIM", "rapports", Map.of("periodeJours", "90"));
        ConfigurerUnModule.VueConfiguration vue =
                configurer.configurer(exploitant, "SQ-GIM", "rapports", Map.of());

        assertThat(vue.historique()).extracting(ConfigurerUnModule.VueVersion::numero).containsExactly(2, 1);
        assertThat(vue.historique().getFirst().valeurs()).containsEntry("periodeJours", "30")
                .containsEntry("fonctionnaliteParc", "true");
        assertThat(vue.historique().getLast().valeurs()).containsEntry("periodeJours", "90");
        assertThat(vue.historique().getLast().signePar()).isEqualTo("essai");
        assertThat(vue.historique().getLast().signeLe()).isEqualTo(HORLOGE.instant());
        assertThat(configurer.consulter(exploitant, "SQ-GIM", "rapports").historique()).hasSize(2);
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
