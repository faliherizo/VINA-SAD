package ca.vinaitsolution.telesoin.domain.plateforme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * US-104 — modules offerts à un tenant.
 *
 * <p>Ce qui est protégé : un module ne s'active pas sans ses dépendances, ne se désactive pas sous
 * un module qui le requiert, et un socle ne bouge pas.
 */
@DisplayName("Modules d'un tenant (US-104)")
class ModulesDuTenantTest {

    private static final IdentifiantEtablissement GIM = new IdentifiantEtablissement("SQ-GIM");
    private static final LocalDate JANVIER = LocalDate.parse("2027-01-01");
    private static final LocalDate MARS = LocalDate.parse("2027-03-01");
    private static final LocalDate JUIN = LocalDate.parse("2027-06-01");

    private static final CatalogueDesModules CATALOGUE = CatalogueDesModules.constituer(List.of(
            DescripteurDeModule.declarer("identite", "1", Set.of(), Set.of("identite"), true),
            DescripteurDeModule.declarer("organisation", "1", Set.of("identite"), Set.of("organisation"), false),
            DescripteurDeModule.declarer("sad-planification", "1", Set.of("organisation"), Set.of("planification"), false),
            DescripteurDeModule.declarer("sad-terrain", "1", Set.of("sad-planification"), Set.of("terrain"), false)));

    private static CleDeModule cle(String valeur) {
        return new CleDeModule(valeur);
    }

    private static ModulesDuTenant planificationActive() {
        return ModulesDuTenant.aucun(GIM)
                .activer(cle("organisation"), JANVIER, CATALOGUE)
                .activer(cle("sad-planification"), JANVIER, CATALOGUE);
    }

    @Nested
    @DisplayName("Activation")
    class Activation {

        @Test
        @DisplayName("un socle est actif sans activation; un module ordinaire, non")
        void etatInitial() {
            ModulesDuTenant aucun = ModulesDuTenant.aucun(GIM);

            assertThat(aucun.estActif(cle("identite"), JANVIER, CATALOGUE)).isTrue();
            assertThat(aucun.estActif(cle("organisation"), JANVIER, CATALOGUE)).isFalse();
            assertThat(aucun.actifsLe(JANVIER, CATALOGUE)).containsExactly(cle("identite"));
            assertThat(aucun.etablissement()).isEqualTo(GIM);
        }

        @Test
        @DisplayName("refuse une dépendance inactive à la date d'effet, en la nommant (RG-104-1)")
        void dependanceInactive() {
            ModulesDuTenant aucun = ModulesDuTenant.aucun(GIM);
            ModulesDuTenant organisationEnMars = aucun.activer(cle("organisation"), MARS, CATALOGUE);
            CleDeModule planification = cle("sad-planification");

            assertThatThrownBy(() -> aucun.activer(cle("sad-terrain"), JANVIER, CATALOGUE))
                    .isInstanceOf(DependanceInactive.class)
                    .hasMessageContaining("« sad-planification »");
            assertThatThrownBy(() -> organisationEnMars.activer(planification, JANVIER, CATALOGUE))
                    .as("la dépendance n'est active qu'en mars")
                    .isInstanceOf(DependanceInactive.class);
            assertThat(organisationEnMars.activer(planification, MARS, CATALOGUE)
                    .estActif(planification, MARS, CATALOGUE)).isTrue();
        }

        @Test
        @DisplayName("la date d'effet est respectée : inactif la veille, actif le jour même (RG-104-3)")
        void dateDEffet() {
            ModulesDuTenant enMars = ModulesDuTenant.aucun(GIM).activer(cle("organisation"), MARS, CATALOGUE);

            assertThat(enMars.estActif(cle("organisation"), MARS.minusDays(1), CATALOGUE)).isFalse();
            assertThat(enMars.estActif(cle("organisation"), MARS, CATALOGUE)).isTrue();
            assertThat(enMars.activationDe(cle("organisation")).orElseThrow().fin()).isEmpty();
        }

        @Test
        @DisplayName("un socle ne s'active pas, un module déjà actif non plus, un module inconnu non plus")
        void refus() {
            ModulesDuTenant actif = planificationActive();
            CleDeModule identite = cle("identite");
            CleDeModule organisation = cle("organisation");

            assertThatThrownBy(() -> actif.activer(identite, JANVIER, CATALOGUE))
                    .isInstanceOf(ModuleSocle.class);
            assertThatThrownBy(() -> actif.activer(organisation, MARS, CATALOGUE))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà actif");
            assertThatThrownBy(() -> actif.activer(cle("inconnu"), MARS, CATALOGUE))
                    .isInstanceOf(DependanceInvalide.class);
        }

        @Test
        @DisplayName("une activation programmée peut être avancée")
        void avancer() {
            ModulesDuTenant enJuin = ModulesDuTenant.aucun(GIM).activer(cle("organisation"), JUIN, CATALOGUE);

            ModulesDuTenant enMars = enJuin.activer(cle("organisation"), MARS, CATALOGUE);

            assertThat(enMars.estActif(cle("organisation"), MARS, CATALOGUE)).isTrue();
        }
    }

    @Nested
    @DisplayName("Désactivation")
    class Desactivation {

        @Test
        @DisplayName("ferme la période à la date choisie; la réactivation rouvre (RG-104-5)")
        void fermetureEtReactivation() {
            ModulesDuTenant ferme = planificationActive().desactiver(cle("sad-planification"), MARS, CATALOGUE);

            assertThat(ferme.estActif(cle("sad-planification"), MARS.minusDays(1), CATALOGUE)).isTrue();
            assertThat(ferme.estActif(cle("sad-planification"), MARS, CATALOGUE)).isFalse();
            assertThat(ferme.activationDe(cle("sad-planification")).orElseThrow().fin()).contains(MARS);

            ModulesDuTenant rouvert = ferme.activer(cle("sad-planification"), JUIN, CATALOGUE);
            assertThat(rouvert.estActif(cle("sad-planification"), JUIN, CATALOGUE)).isTrue();
        }

        @Test
        @DisplayName("refuse si un module actif ensuite le requiert, en le nommant (RG-104-2)")
        void requisParUnAutre() {
            ModulesDuTenant terrain = planificationActive().activer(cle("sad-terrain"), MARS, CATALOGUE);
            CleDeModule planification = cle("sad-planification");

            assertThatThrownBy(() -> terrain.desactiver(planification, JUIN, CATALOGUE))
                    .isInstanceOf(ModuleRequisParUnAutre.class)
                    .hasMessageContaining("« sad-terrain »");

            ModulesDuTenant terrainFerme = terrain.desactiver(cle("sad-terrain"), JUIN, CATALOGUE);
            assertThat(terrainFerme.desactiver(planification, JUIN, CATALOGUE)
                    .estActif(planification, JUIN, CATALOGUE)).isFalse();
        }

        @Test
        @DisplayName("désactiver avant la date d'effet annule l'activation")
        void annulation() {
            ModulesDuTenant enJuin = ModulesDuTenant.aucun(GIM).activer(cle("organisation"), JUIN, CATALOGUE);

            ModulesDuTenant annule = enJuin.desactiver(cle("organisation"), MARS, CATALOGUE);

            assertThat(annule.activationDe(cle("organisation"))).isEmpty();
        }

        @Test
        @DisplayName("refuse un socle et un module inactif")
        void refus() {
            ModulesDuTenant actif = planificationActive();
            ModulesDuTenant ferme = actif.desactiver(cle("sad-planification"), MARS, CATALOGUE);
            CleDeModule planification = cle("sad-planification");

            assertThatThrownBy(() -> actif.desactiver(cle("identite"), MARS, CATALOGUE))
                    .isInstanceOf(ModuleSocle.class);
            assertThatThrownBy(() -> ferme.desactiver(planification, JUIN, CATALOGUE))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("n'est pas actif");
            assertThatThrownBy(() -> ModulesDuTenant.aucun(GIM).desactiver(planification, JUIN, CATALOGUE))
                    .hasMessageContaining("n'est pas actif");
        }
    }

    @Nested
    @DisplayName("Invariantes")
    class Invariantes {

        @Test
        @DisplayName("une activation porte un module, un début, et une fin postérieure au début")
        void activationValide() {
            CleDeModule organisation = cle("organisation");

            assertThatThrownBy(() -> new ActivationDeModule(null, JANVIER, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ActivationDeModule(organisation, null, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ActivationDeModule(organisation, MARS, MARS))
                    .hasMessageContaining("suit son début");
        }

        @Test
        @DisplayName("l'état exige un établissement et ne s'altère pas de l'extérieur")
        void etat() {
            Map<CleDeModule, ActivationDeModule> activations = planificationActive().activations();

            assertThatThrownBy(() -> new ModulesDuTenant(null, Map.of()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThat(new ModulesDuTenant(GIM, null).activations()).isEmpty();
            assertThatThrownBy(activations::clear).isInstanceOf(UnsupportedOperationException.class);
        }

        @Test
        @DisplayName("l'erreur de module inactif porte le module et un code stable")
        void moduleInactif() {
            ModuleInactif erreur = new ModuleInactif(cle("organisation"));

            assertThat(erreur.module()).isEqualTo(cle("organisation"));
            assertThat(erreur.getMessage()).contains("« organisation »");
            assertThat(ModuleInactif.CODE).isEqualTo("erreur.module-indisponible");
        }

        @Test
        @DisplayName("le catalogue dit si un module est socle, y compris un module inconnu")
        void socle() {
            assertThat(CATALOGUE.estSocle(cle("identite"))).isTrue();
            assertThat(CATALOGUE.estSocle(cle("organisation"))).isFalse();
            assertThat(CATALOGUE.estSocle(cle("inconnu"))).isFalse();
        }
    }
}
