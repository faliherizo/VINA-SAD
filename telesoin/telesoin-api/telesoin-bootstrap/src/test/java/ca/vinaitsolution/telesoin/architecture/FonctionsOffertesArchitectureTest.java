package ca.vinaitsolution.telesoin.architecture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.ConfigurationModules;
import ca.vinaitsolution.telesoin.ConfigurationNavigation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.EcranDeNavigation;
import ca.vinaitsolution.telesoin.domain.plateforme.PlanDeNavigation;
import ca.vinaitsolution.telesoin.domain.plateforme.Surface;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * FONC-S12 — aucune fonction n'est retirée sans décision (Contrat 10.17, 13.03 d).
 *
 * <p>Le contrat permet la résiliation si une modification « élimine en totalité ou substantiellement
 * une fonctionnalité importante » (13.03 d). Ce qui se retire sans bruit — un module, une adresse
 * d'API, un écran — ne se remarque qu'en production. Cet essai compare donc l'inventaire du code
 * (modules de {@link ConfigurationModules}, adresses des contrôleurs, écrans de
 * {@link ConfigurationNavigation}) à l'inventaire de référence versionné,
 * {@code telesoin-api/fonctions-offertes.txt} :
 *
 * <ul>
 *   <li><strong>retrait</strong> : une entrée de la référence absente du code fait échouer la
 *       construction, sauf si sa ligne est devenue « retrait … | décision : &lt;référence&gt; »;</li>
 *   <li><strong>ajout</strong> : une fonction du code absente de la référence fait aussi échouer,
 *       pour que la référence reste exacte — sinon une fonction ajoutée puis retirée entre deux
 *       relectures passerait sans trace. Pour la consigner :
 *       {@code mvn -o install -Dtest=FonctionsOffertesArchitectureTest -Dinventaire.consigner=true}
 *       depuis telesoin-api, puis relire et committer le fichier. La consignation n'ajoute que des
 *       entrées : elle ne retire jamais rien.</li>
 * </ul>
 */
@DisplayName("Aucune fonction retirée sans décision (FONC-S12)")
class FonctionsOffertesArchitectureTest {

    /** Répertoire de travail des essais : telesoin-bootstrap. */
    private static final Path REFERENCE = Path.of("../fonctions-offertes.txt");
    private static final String ENTETE = """
            # Inventaire de référence des fonctions offertes — FONC-S12 (Contrat 10.17, 10.21, 13.03 d)
            #
            # Vérifié par FonctionsOffertesArchitectureTest à chaque construction.
            # - Ajout : lancer depuis telesoin-api
            #     mvn -o install -Djacoco.skip=true -Dtest=FonctionsOffertesArchitectureTest \\
            #         -Dsurefire.failIfNoSpecifiedTests=false -Dinventaire.consigner=true
            #   puis relire et committer ce fichier.
            # - Retrait : remplacer la ligne de l'entrée par
            #     retrait <entrée> | décision : <référence de la décision écrite (ADR, procès-verbal, avis)>
            #   Sans décision consignée, la construction échoue.
            """;

    private static List<DescripteurDeModule> declarations() throws Exception {
        ConfigurationModules configuration = new ConfigurationModules();
        List<DescripteurDeModule> declarations = new ArrayList<>();
        for (Method methode : ConfigurationModules.class.getDeclaredMethods()) {
            if (methode.getReturnType() == DescripteurDeModule.class) {
                declarations.add((DescripteurDeModule) methode.invoke(configuration));
            }
        }
        return declarations;
    }

    /** Calculé une fois : la lecture des contrôleurs par réflexion coûte quelques secondes. */
    private static SortedSet<String> inventaireCalcule;

    private static synchronized SortedSet<String> inventaireDuCode() throws Exception {
        if (inventaireCalcule == null) {
            inventaireCalcule = calculerLInventaire();
        }
        return inventaireCalcule;
    }

    private static SortedSet<String> calculerLInventaire() throws Exception {
        SortedSet<String> inventaire = new TreeSet<>();
        List<DescripteurDeModule> declarations = declarations();
        declarations.forEach(module -> inventaire.add("module " + module.cle().valeur()));

        PlanDeNavigation plan = new ConfigurationNavigation()
                .planDeNavigation(CatalogueDesModules.constituer(declarations));
        for (Surface surface : Surface.values()) {
            for (EcranDeNavigation ecran : plan.ouverts(surface, EnumSet.allOf(Role.class), module -> true)) {
                inventaire.add("ecran " + surface + " " + ecran.chemin());
            }
        }
        inventaire.addAll(adressesHttp());
        return inventaire;
    }

    private static SortedSet<String> adressesHttp() throws Exception {
        SortedSet<String> adresses = new TreeSet<>();
        for (JavaClass classe : new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                // Les archives d'essai (-tests.jar) échappent à l'option précédente, qui ne reconnaît que les
                // répertoires : leurs classes peuvent hériter d'essais d'un autre module, absents d'ici.
                .withImportOption(emplacement -> !emplacement.contains("-tests.jar"))
                .importPackages("ca.vinaitsolution.telesoin.infrastructure")) {
            Class<?> type = Class.forName(classe.getName(), false, FonctionsOffertesArchitectureTest.class.getClassLoader());
            if (!AnnotatedElementUtils.hasAnnotation(type, Controller.class)) {
                continue;
            }
            RequestMapping racine = AnnotatedElementUtils.findMergedAnnotation(type, RequestMapping.class);
            for (Method methode : type.getDeclaredMethods()) {
                RequestMapping projection = AnnotatedElementUtils.findMergedAnnotation(methode, RequestMapping.class);
                if (projection != null) {
                    ajouter(adresses, racine, projection);
                }
            }
        }
        return adresses;
    }

    private static void ajouter(Set<String> adresses, RequestMapping racine, RequestMapping projection) {
        String[] prefixes = racine == null || racine.path().length == 0 ? new String[] {""} : racine.path();
        String[] chemins = projection.path().length == 0 ? new String[] {""} : projection.path();
        List<String> verbes = projection.method().length == 0 ? List.of("*")
                : java.util.Arrays.stream(projection.method()).map(Enum::name).toList();
        for (String prefixe : prefixes) {
            for (String chemin : chemins) {
                for (String verbe : verbes) {
                    adresses.add("http " + verbe + " " + prefixe + chemin);
                }
            }
        }
    }

    @Test
    @DisplayName("le code offre tout ce que la référence inventorie, sauf les retraits décidés")
    void aucunRetraitSansDecision() throws Exception {
        SortedSet<String> courantes = inventaireDuCode();
        InventaireDesFonctions reference = InventaireDesFonctions.lire(
                Files.readString(REFERENCE, StandardCharsets.UTF_8));
        if (Boolean.getBoolean("inventaire.consigner")) {
            Files.writeString(REFERENCE, reference.avecLesAjouts(ENTETE, courantes), StandardCharsets.UTF_8);
            reference = InventaireDesFonctions.lire(Files.readString(REFERENCE, StandardCharsets.UTF_8));
        }

        InventaireDesFonctions.Ecarts ecarts = reference.comparer(courantes);

        assertThat(ecarts.retireesSansDecision())
                .as("Fonctions retirées sans décision. Si le retrait est voulu, remplacez leur ligne dans "
                        + "fonctions-offertes.txt par « retrait <entrée> | décision : <référence> ».")
                .isEmpty();
        assertThat(ecarts.ajoutsNonConsignes())
                .as("Fonctions absentes de fonctions-offertes.txt : relancez cet essai avec "
                        + "-Dinventaire.consigner=true, relisez et committez le fichier.")
                .isEmpty();
        assertThat(ecarts.retraitsReintroduits())
                .as("Retraits décidés mais présents dans le code : remettez la ligne en entrée offerte.")
                .isEmpty();
        assertThat(ecarts.offertesEtRetirees()).as("Entrées à la fois offertes et retirées.").isEmpty();
    }

    @Test
    @DisplayName("l'inventaire du code couvre les trois sortes de fonctions, la nouvelle comprise")
    void inventaireComplet() throws Exception {
        SortedSet<String> courantes = inventaireDuCode();

        assertThat(courantes).contains("module plateforme", "ecran WEB /nouveautes", "ecran MOBILE compte",
                "http GET /api/nouveautes", "http GET /api/navigation");
        assertThat(courantes.stream().filter(entree -> entree.startsWith("http ")).count()).isGreaterThan(100);
    }

    /** La règle elle-même, éprouvée sur un inventaire fabriqué : une porte jamais vue fermée ne prouve rien. */
    @Nested
    @DisplayName("Règle de comparaison")
    class Regle {

        private final InventaireDesFonctions reference = InventaireDesFonctions.lire("""
                # commentaire
                module a
                http GET /api/x

                ecran WEB /y
                retrait http GET /api/ancienne | décision : DEC-2027-03 (comité du 2027-03-14)
                """);

        @Test
        @DisplayName("un retrait non consigné est relevé")
        void retraitSansDecision() {
            InventaireDesFonctions.Ecarts ecarts = reference.comparer(Set.of("module a", "ecran WEB /y"));

            assertThat(ecarts.retireesSansDecision()).containsExactly("http GET /api/x");
            assertThat(ecarts.aucun()).isFalse();
        }

        @Test
        @DisplayName("un retrait consigné avec sa décision est accepté")
        void retraitDecide() {
            InventaireDesFonctions.Ecarts ecarts =
                    reference.comparer(Set.of("module a", "http GET /api/x", "ecran WEB /y"));

            assertThat(ecarts.aucun()).isTrue();
            assertThat(reference.retraits()).containsEntry("http GET /api/ancienne",
                    "DEC-2027-03 (comité du 2027-03-14)");
        }

        @Test
        @DisplayName("un ajout non consigné est relevé, puis consigné sans rien retirer")
        void ajout() {
            Set<String> courantes = Set.of("module a", "module b", "ecran WEB /y");

            assertThat(reference.comparer(courantes).ajoutsNonConsignes()).containsExactly("module b");
            InventaireDesFonctions consigne = InventaireDesFonctions.lire(reference.avecLesAjouts("# e\n", courantes));
            assertThat(consigne.offertes()).contains("module b", "http GET /api/x");
            assertThat(consigne.retraits()).containsKey("http GET /api/ancienne");
            assertThat(consigne.comparer(courantes).retireesSansDecision()).containsExactly("http GET /api/x");
        }

        @Test
        @DisplayName("un retrait réintroduit, ou une entrée à la fois offerte et retirée, est relevé")
        void contradictions() {
            InventaireDesFonctions double_ = InventaireDesFonctions.lire("""
                    module a
                    retrait module a | décision : ADR-0099
                    """);

            InventaireDesFonctions.Ecarts ecarts = double_.comparer(Set.of("module a"));
            assertThat(ecarts.retraitsReintroduits()).containsExactly("module a");
            assertThat(ecarts.offertesEtRetirees()).containsExactly("module a");
        }

        @Test
        @DisplayName("un retrait sans décision, ou une ligne inconnue, est refusé à la lecture")
        void malFormee() {
            assertThatThrownBy(() -> InventaireDesFonctions.lire("retrait module a | décision :   \n"))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> InventaireDesFonctions.lire("retrait module a\n"))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> InventaireDesFonctions.lire("adresse /api/x\n"))
                    .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("adresse /api/x");
        }
    }
}
