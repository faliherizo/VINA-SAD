package ca.vinaitsolution.telesoin.documentation;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.documentation.ArticleDAide;
import ca.vinaitsolution.telesoin.domain.documentation.RattachementDAide;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.plateforme.EcranDeNavigation;
import ca.vinaitsolution.telesoin.domain.plateforme.Surface;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * FONC-S10 (Contrat 10.15, 0.01.08) — le mode d'emploi couvre <strong>chaque</strong> écran du
 * plan de navigation, et ne décrit aucun écran qui n'y figure pas.
 *
 * <p>C'est ce qui empêche la documentation de dériver : un écran ajouté à
 * {@code ConfigurationNavigation} sans sa section fait échouer la construction, et l'écart est
 * nommé. Le contrat exige une documentation remise avec la Solution (10.15) et permettant de
 * l'utiliser adéquatement (0.01.08 b) : un écran non documenté y manque, quelle que soit la
 * qualité du reste.
 *
 * <p>Chaque vérification vaut pour <strong>chaque langue</strong> de l'interface (critère 1.2, ADR-0122) : la
 * section d'aide d'un écran et le lien qui y ramène (chemin de l'écran) existent dans chacune.
 */
@DisplayName("FONC-S10 — le mode d'emploi couvre la navigation")
class ModeDEmploiCouvreLaNavigationTest {

    private static ModeDEmploiLivre livre;

    /**
     * Écrans documentés hors du plan de navigation, énumérés un à un. L'accueil n'est pas une destination du plan : la
     * rubrique « Ma journée » / « Accueil » du rail y mène pour toute personne connectée, et il se compose selon le
     * rôle (ADR-0181, note 6, US-573) — l'y déclarer aurait ouvert une entrée de rail de plus à chaque rôle. La page
     * « Messages » (avis réunis) non plus : l'entrée « Messages » de la barre supérieure y mène, et chaque avis s'y lit
     * selon l'écran qui l'offre (ADR-0181, note 13, US-580).
     */
    private static final Set<String> HORS_DU_PLAN = Set.of(Surface.WEB + " /accueil", Surface.WEB + " /messages");

    @BeforeAll
    static void charger() throws Exception {
        livre = ModeDEmploiLivre.charger();
    }

    static List<LangueDeLibelle> langues() {
        return List.copyOf(livre.langues);
    }

    private static List<RattachementDAide> sectionsDEcran(LangueDeLibelle langue) {
        return livre.articles(langue).stream()
                .map(ArticleDAide::rattachement)
                .filter(RattachementDAide::porteSurUnEcran)
                .toList();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("langues")
    @DisplayName("chaque écran du plan, web et mobile, a sa section — une seule")
    void chaqueEcranASaSection(LangueDeLibelle langue) {
        List<String> sansSection = livre.ecrans().stream()
                .filter(ecran -> sectionsDEcran(langue).stream().noneMatch(s -> s.designe(ecran)))
                .map(ecran -> ecran.surface() + " " + ecran.chemin())
                .toList();
        List<String> enDouble = livre.ecrans().stream()
                .filter(ecran -> sectionsDEcran(langue).stream().filter(s -> s.designe(ecran)).count() > 1)
                .map(ecran -> ecran.surface() + " " + ecran.chemin())
                .toList();

        assertThat(sansSection)
                .as("écrans sans section dans aide/modules/<module>.json (rubrique « ecrans »)")
                .isEmpty();
        assertThat(enDouble).as("écrans documentés deux fois").isEmpty();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("langues")
    @DisplayName("aucune section ne décrit un écran absent du plan")
    void aucuneSectionOrpheline(LangueDeLibelle langue) {
        List<EcranDeNavigation> ecrans = livre.ecrans();
        List<String> orphelines = sectionsDEcran(langue).stream()
                .filter(section -> ecrans.stream().noneMatch(section::designe))
                .map(section -> section.surface() + " " + section.ecran())
                .filter(ecran -> !HORS_DU_PLAN.contains(ecran))
                .toList();

        assertThat(orphelines).as("sections d'écrans que le plan ne déclare pas").isEmpty();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("langues")
    @DisplayName("la section d'un écran est rangée dans le fichier du module qui le fournit")
    void rangeeDansSonModule(LangueDeLibelle langue) {
        List<String> malRangees = livre.ecrans().stream()
                .flatMap(ecran -> sectionsDEcran(langue).stream()
                        .filter(section -> section.designe(ecran))
                        .filter(section -> !section.module().equals(ecran.module()))
                        .map(section -> ecran.chemin() + " : " + section.module() + " au lieu de "
                                + ecran.module()))
                .toList();

        assertThat(malRangees).isEmpty();
    }
}
