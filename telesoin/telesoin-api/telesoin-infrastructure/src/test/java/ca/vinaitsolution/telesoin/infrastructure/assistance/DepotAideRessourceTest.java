package ca.vinaitsolution.telesoin.infrastructure.assistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.documentation.ArticleDAide;
import ca.vinaitsolution.telesoin.domain.documentation.RattachementDAide;
import ca.vinaitsolution.telesoin.domain.documentation.SectionDAide;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.Surface;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Mode d'emploi lu depuis les ressources, un fichier par module (FONC-S10).
 *
 * <p>Ce que ces essais protègent n'est pas la lecture d'un fichier : c'est qu'il n'y ait
 * <strong>qu'un</strong> mode d'emploi, découpé par module. Un guide automatisé qui aurait eu sa
 * propre copie aurait fini par affirmer des choses que l'écran ne dit plus, et rien n'aurait
 * signalé la divergence. Que chaque écran du plan ait sa section est vérifié avec le plan réel,
 * au démarrage de l'application (ModeDEmploiCouvreLaNavigationTest).
 */
class DepotAideRessourceTest {

    private static final List<CleDeModule> MODULES_LIVRES = Stream.of("plateforme", "referentiel",
                    "identite", "modele", "organisation", "usager", "questionnaires",
                    "telesurveillance", "dossier-sante", "education", "espace-usager",
                    "objets-connectes", "communication", "rapports", "ia-assistance")
            .map(CleDeModule::new)
            .toList();
    private static final CleDeModule ESSAI = new CleDeModule("essai");

    private final List<ArticleDAide> livres =
            new DepotAideRessource(new ObjectMapper(), MODULES_LIVRES).articles();

    private static List<SectionDAide> sections(List<ArticleDAide> articles) {
        return articles.stream().map(ArticleDAide::section).toList();
    }

    @Test
    @DisplayName("charge les écrans, les parcours et les questions de chaque module livré")
    void charge_le_corpus_livre() {
        assertThat(livres).isNotEmpty().allSatisfy(article -> {
            assertThat(article.section().titre()).isNotBlank();
            assertThat(article.section().contenu()).isNotBlank();
        });
        assertThat(livres).extracting(article -> article.rattachement().module())
                .contains(new CleDeModule("telesurveillance"), new CleDeModule("plateforme"));
    }

    @Test
    @DisplayName("rattache chaque rubrique : l'écran à sa surface, le parcours et la question au module")
    void rattache_chaque_rubrique() {
        List<ArticleDAide> articles = new DepotAideRessource(new ObjectMapper(),
                List.of(ESSAI), "/aide-essai/").articles();

        assertThat(articles).extracting(ArticleDAide::rattachement).containsExactly(
                RattachementDAide.aLEcran(ESSAI, Surface.WEB, "/essai"),
                RattachementDAide.aLEcran(ESSAI, Surface.MOBILE, "essai"),
                RattachementDAide.auModule(ESSAI),
                RattachementDAide.auModule(ESSAI));
        assertThat(articles.get(0).section().contenu())
                .isEqualTo("À quoi sert l'écran — Essayer.\nEn cas de difficulté — Recommencer.");
        assertThat(articles.get(2).section().roles()).containsExactly(Role.ROLE_TS_PILOTAGE);
        assertThat(articles.get(3).section().pourQui()).isEqualTo("Tout le monde");
    }

    @Test
    @DisplayName("réunit les étapes d'un parcours en une seule section")
    void regroupe_les_etapes_d_un_parcours() {
        SectionDAide inscription = sections(livres).stream()
                .filter(section -> section.titre().equals("Inscrire une personne au suivi"))
                .findFirst()
                .orElseThrow();

        assertThat(inscription.contenu().lines()).hasSizeGreaterThan(1);
        assertThat(inscription.roles()).containsExactly(Role.ROLE_TS_INSCRIPTION);
    }

    @Test
    @DisplayName("chaque métier de la plateforme trouve au moins un parcours")
    void couvre_les_metiers_de_la_plateforme() {
        for (Role role : List.of(Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE,
                Role.ROLE_TS_PARC, Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_ADMINISTRATION,
                Role.ROLE_TS_USAGER)) {
            assertThat(sections(livres))
                    .filteredOn(section -> !section.roles().isEmpty() && section.concerne(role))
                    .withFailMessage("aucun parcours pour %s", role)
                    .isNotEmpty();
        }
    }

    @Test
    @DisplayName("un module sans fichier n'apporte rien, mais un corpus entièrement vide est refusé")
    void module_sans_fichier() {
        assertThat(new DepotAideRessource(new ObjectMapper(),
                List.of(new CleDeModule("absent"), ESSAI), "/aide-essai/").articles()).hasSize(4);
        assertThatThrownBy(() -> new DepotAideRessource(new ObjectMapper(),
                List.of(new CleDeModule("absent")), "/aide-essai/"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("vide");
    }

    @Test
    @DisplayName("un fichier illisible ou une surface inconnue fait échouer le démarrage")
    void fichier_illisible() {
        assertThatThrownBy(() -> new DepotAideRessource(new ObjectMapper(),
                List.of(new CleDeModule("illisible")), "/aide-essai/"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("illisible.json");
        assertThatThrownBy(() -> new DepotAideRessource(new ObjectMapper(),
                List.of(new CleDeModule("surface-inconnue")), "/aide-essai/"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("surface-inconnue.json");
    }

    @Test
    @DisplayName("le corpus ne se laisse pas modifier, et n'est pas relu à chaque appel")
    void expose_une_liste_immuable() {
        DepotAideRessource depot = new DepotAideRessource(new ObjectMapper(), MODULES_LIVRES);

        assertThat(depot.articles()).isSameAs(depot.articles());
        assertThatThrownBy(() -> depot.articles().add(livres.get(0)))
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
