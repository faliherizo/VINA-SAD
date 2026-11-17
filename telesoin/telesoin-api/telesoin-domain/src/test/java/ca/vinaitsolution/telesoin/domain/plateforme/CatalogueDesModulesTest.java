package ca.vinaitsolution.telesoin.domain.plateforme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * US-103 — catalogue des modules déclaré par le code.
 *
 * <p>Ce qui est protégé : on ne démarre pas avec un catalogue incohérent (doublon, dépendance vers
 * l'inconnu, cycle), et une ligne de catalogue n'est jamais effacée.
 */
@DisplayName("Catalogue des modules (US-103)")
class CatalogueDesModulesTest {

    private static final Instant HIER = Instant.parse("2026-11-15T12:00:00Z");
    private static final Instant MAINTENANT = Instant.parse("2026-11-16T12:00:00Z");

    private static DescripteurDeModule module(String cle, Set<String> dependances, String... contextes) {
        return DescripteurDeModule.declarer(cle, "1.0", dependances, Set.of(contextes), false);
    }

    private static CleDeModule cle(String valeur) {
        return new CleDeModule(valeur);
    }

    @Nested
    @DisplayName("Déclarations")
    class Declarations {

        @Test
        @DisplayName("une clé de module est en minuscules, chiffres et tirets")
        void formeDeLaCle() {
            assertThat(cle("sad-planification").toString()).isEqualTo("sad-planification");
            assertThatThrownBy(() -> new CleDeModule("Usager")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new CleDeModule("a")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new CleDeModule(null)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("la clé de libellé est dérivée de la clé : aucun libellé écrit dans le code")
        void cleDeLibelle() {
            DescripteurDeModule usager = module("usager", Set.of(), "usager");

            assertThat(usager.cleLibelle()).isEqualTo("module.usager.libelle");
            assertThat(usager.socle()).isFalse();
        }

        @Test
        @DisplayName("un module déclare sa clé, sa version, son libellé et au moins un contexte")
        void champsObligatoires() {
            TreeSet<String> contextes = new TreeSet<>(Set.of("usager"));
            CleDeModule usager = cle("usager");

            assertThatThrownBy(() -> new DescripteurDeModule(null, "1", "l", null, contextes, false))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DescripteurDeModule(usager, " ", "l", null, contextes, false))
                    .hasMessageContaining("sa version");
            assertThatThrownBy(() -> new DescripteurDeModule(usager, "1", null, null, contextes, false))
                    .hasMessageContaining("libellé");
            assertThatThrownBy(() -> new DescripteurDeModule(usager, "1", "l", null, null, false))
                    .hasMessageContaining("aucun contexte");
        }

        @Test
        @DisplayName("un module ne se requiert pas lui-même")
        void pasDAutoDependance() {
            Set<String> lui = Set.of("usager");

            assertThatThrownBy(() -> module("usager", lui, "usager"))
                    .isInstanceOf(DependanceInvalide.class);
        }

        @Test
        @DisplayName("ses ensembles ne se modifient pas après déclaration")
        void immuable() {
            DescripteurDeModule usager = module("usager", Set.of(), "usager");
            var dependances = usager.dependances();
            var contextes = usager.contextes();

            assertThatThrownBy(() -> dependances.add(cle("autre")))
                    .isInstanceOf(UnsupportedOperationException.class);
            assertThatThrownBy(() -> contextes.add("autre"))
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }

    @Nested
    @DisplayName("Constitution")
    class Constitution {

        @Test
        @DisplayName("refuse une clé déclarée deux fois (RG-103-2)")
        void cleEnDouble() {
            List<DescripteurDeModule> declarations = List.of(module("usager", Set.of(), "usager"),
                    module("usager", Set.of(), "consentement"));

            assertThatThrownBy(() -> CatalogueDesModules.constituer(declarations))
                    .isInstanceOf(DeclarationEnDouble.class).hasMessageContaining("usager");
        }

        @Test
        @DisplayName("refuse un contexte revendiqué par deux modules")
        void contexteEnDouble() {
            List<DescripteurDeModule> declarations = List.of(module("usager", Set.of(), "usager"),
                    module("dossier", Set.of(), "usager"));

            assertThatThrownBy(() -> CatalogueDesModules.constituer(declarations))
                    .isInstanceOf(DeclarationEnDouble.class)
                    .hasMessageContaining("« usager »").hasMessageContaining("« dossier »");
        }

        @Test
        @DisplayName("refuse une dépendance vers un module non déclaré (RG-103-3)")
        void dependanceInconnue() {
            List<DescripteurDeModule> declarations =
                    List.of(module("sad-planification", Set.of("organisation"), "planification"));

            assertThatThrownBy(() -> CatalogueDesModules.constituer(declarations))
                    .isInstanceOf(DependanceInvalide.class)
                    .hasMessageContaining("« sad-planification » requiert « organisation »");
        }

        @Test
        @DisplayName("refuse un cycle, en nommant les modules qui le forment (RG-103-3)")
        void cycle() {
            List<DescripteurDeModule> declarations = List.of(
                    module("alpha", Set.of("beta"), "a"),
                    module("beta", Set.of("gamma"), "b"),
                    module("gamma", Set.of("alpha"), "c"));

            assertThatThrownBy(() -> CatalogueDesModules.constituer(declarations))
                    .isInstanceOf(DependanceInvalide.class)
                    .hasMessageContaining("« alpha »").hasMessageContaining("beta");
        }

        @Test
        @DisplayName("calcule la fermeture des dépendances et le propriétaire de chaque contexte")
        void fermeture() {
            CatalogueDesModules catalogue = CatalogueDesModules.constituer(List.of(
                    module("identite", Set.of(), "identite"),
                    module("usager", Set.of("identite"), "usager", "consentement"),
                    module("telesurveillance", Set.of("usager"), "mesure"),
                    module("rapports", Set.of("telesurveillance", "usager"), "rapport")));

            assertThat(catalogue.fermetureDesDependances(cle("rapports")))
                    .containsExactly(cle("identite"), cle("telesurveillance"), cle("usager"));
            assertThat(catalogue.fermetureDesDependances(cle("identite"))).isEmpty();
            assertThat(catalogue.proprietaireDe("consentement")).contains(cle("usager"));
            assertThat(catalogue.proprietaireDe("inconnu")).isEmpty();
            assertThat(catalogue.modules()).extracting(DescripteurDeModule::cle)
                    .containsExactly(cle("identite"), cle("rapports"), cle("telesurveillance"),
                            cle("usager"));
            assertThatThrownBy(() -> catalogue.fermetureDesDependances(cle("inconnu")))
                    .isInstanceOf(DependanceInvalide.class);
        }
    }

    @Nested
    @DisplayName("Rapprochement avec le catalogue persisté (RG-103-4)")
    class Rapprochement {

        private final CatalogueDesModules catalogue = CatalogueDesModules.constituer(List.of(
                module("identite", Set.of(), "identite"),
                DescripteurDeModule.declarer("usager", "2.0", Set.of("identite"), Set.of("usager"),
                        true)));

        @Test
        @DisplayName("au premier démarrage, chaque module apparaît, daté de maintenant")
        void premierDemarrage() {
            List<ModuleAuCatalogue> lignes = catalogue.rapprocher(List.of(), MAINTENANT);

            assertThat(lignes).extracting(ModuleAuCatalogue::cle)
                    .containsExactly(cle("identite"), cle("usager"));
            ModuleAuCatalogue usager = lignes.get(1);
            assertThat(usager.declareA()).isEqualTo(MAINTENANT);
            assertThat(usager.version()).isEqualTo("2.0");
            assertThat(usager.socle()).isTrue();
            assertThat(usager.dependances()).containsExactly(cle("identite"));
            assertThat(usager.estRetire()).isFalse();
            assertThat(usager.retrait()).isEmpty();
        }

        @Test
        @DisplayName("un module existant garde sa date d'apparition et prend la nouvelle version")
        void miseAJour() {
            ModuleAuCatalogue ancien = new ModuleAuCatalogue(cle("usager"), "1.0",
                    "module.usager.libelle", null, false, HIER, null);

            ModuleAuCatalogue usager = catalogue.rapprocher(List.of(ancien), MAINTENANT).get(1);

            assertThat(usager.declareA()).isEqualTo(HIER);
            assertThat(usager.version()).isEqualTo("2.0");
        }

        @Test
        @DisplayName("un module absent du code est daté de son retrait, une seule fois, sans être effacé")
        void retrait() {
            ModuleAuCatalogue disparu = new ModuleAuCatalogue(cle("ancien"), "1.0",
                    "module.ancien.libelle", null, false, HIER, null);

            ModuleAuCatalogue retire = catalogue.rapprocher(List.of(disparu), MAINTENANT).getFirst();
            assertThat(retire.cle()).isEqualTo(cle("ancien"));
            assertThat(retire.retrait()).contains(MAINTENANT);

            ModuleAuCatalogue toujours = catalogue
                    .rapprocher(List.of(retire), MAINTENANT.plusSeconds(3600)).getFirst();
            assertThat(toujours.retrait()).as("la date du premier retrait est conservée")
                    .contains(MAINTENANT);
        }

        @Test
        @DisplayName("un module retiré puis redéclaré redevient disponible")
        void retour() {
            ModuleAuCatalogue retire = new ModuleAuCatalogue(cle("identite"), "0.9",
                    "module.identite.libelle", null, false, HIER, HIER);

            ModuleAuCatalogue identite = catalogue.rapprocher(List.of(retire), MAINTENANT).getFirst();

            assertThat(identite.estRetire()).isFalse();
            assertThat(identite.declareA()).isEqualTo(HIER);
        }
    }
}
