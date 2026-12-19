package ca.vinaitsolution.telesoin.infrastructure.assistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.documentation.ArticleDAide;
import ca.vinaitsolution.telesoin.domain.documentation.RattachementDAide;
import ca.vinaitsolution.telesoin.domain.documentation.SectionDAide;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.Surface;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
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
    private static final LangueDeLibelle ANGLAIS = new LangueDeLibelle("en");

    private final List<ArticleDAide> livres =
            new DepotAideRessource(JsonMapper.builderWithJackson2Defaults().build(), MODULES_LIVRES, List.of(ANGLAIS)).articles();

    private static DepotAideRessource essai(String racine, CleDeModule... modules) {
        return new DepotAideRessource(JsonMapper.builderWithJackson2Defaults().build(), List.of(modules), List.of(ANGLAIS), racine);
    }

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
        List<ArticleDAide> articles = essai("/aide-essai/", ESSAI).articles();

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
        assertThat(essai("/aide-essai/", new CleDeModule("absent"), ESSAI).articles()).hasSize(4);
        assertThatThrownBy(() -> essai("/aide-essai/", new CleDeModule("absent")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("vide");
    }

    @Test
    @DisplayName("un fichier illisible ou une surface inconnue fait échouer le démarrage")
    void fichier_illisible() {
        assertThatThrownBy(() -> essai("/aide-essai/", new CleDeModule("illisible")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("illisible.json");
        assertThatThrownBy(() -> essai("/aide-essai/", new CleDeModule("surface-inconnue")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("surface-inconnue.json");
    }

    @Test
    @DisplayName("le corpus ne se laisse pas modifier, et n'est pas relu à chaque appel")
    void expose_une_liste_immuable() {
        DepotAideRessource depot = new DepotAideRessource(JsonMapper.builderWithJackson2Defaults().build(), MODULES_LIVRES, List.of(ANGLAIS));

        assertThat(depot.articles()).isSameAs(depot.articles());
        assertThat(depot.articles(ANGLAIS)).isSameAs(depot.articles(ANGLAIS));
        assertThatThrownBy(() -> depot.articles().add(livres.get(0)))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> depot.articles(ANGLAIS).add(livres.get(0)))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    @DisplayName("ADR-0122 — la page traduite garde ses rattachements, change son texte et porte sa langue")
    void sert_la_page_traduite() {
        DepotAideRessource depot = essai("/aide-essai/", ESSAI);

        List<ArticleDAide> anglais = depot.articles(ANGLAIS);

        assertThat(anglais).extracting(ArticleDAide::rattachement)
                .containsExactlyElementsOf(depot.articles().stream().map(ArticleDAide::rattachement).toList());
        assertThat(anglais).extracting(ArticleDAide::langue).containsOnly(ANGLAIS);
        assertThat(anglais.get(0).section().contenu())
                .isEqualTo("What the screen is for — Try.\nIf something goes wrong — Start again.");
        assertThat(anglais.get(2).section().roles()).containsExactly(Role.ROLE_TS_PILOTAGE);
        assertThat(anglais.get(3).section().pourQui()).isEqualTo("Everyone");
        assertThat(depot.articles()).extracting(ArticleDAide::langue).containsOnly(LangueDeLibelle.FRANCAIS);
    }

    @Test
    @DisplayName("ADR-0122 — une page sans traduction, ou une langue non déclarée, est servie en français")
    void repli_francais_par_page() {
        DepotAideRessource depot = essai("/aide-essai/", ESSAI, new CleDeModule("surface-valide-absente"));
        DepotAideRessource sansTraduction = new DepotAideRessource(JsonMapper.builderWithJackson2Defaults().build(),
                List.of(ESSAI), List.of(), "/aide-essai/");
        DepotAideRessource avecPageFrancaise = essai("/aide-essai-traduction-absente/", ESSAI);

        assertThat(depot.articles(ANGLAIS)).hasSize(4);
        assertThat(sansTraduction.articles(ANGLAIS)).isSameAs(sansTraduction.articles());
        assertThat(depot.articles(new LangueDeLibelle("de"))).isSameAs(depot.articles());
        assertThat(avecPageFrancaise.articles(ANGLAIS)).isEqualTo(avecPageFrancaise.articles())
                .extracting(ArticleDAide::langue).containsOnly(LangueDeLibelle.FRANCAIS);
    }

    @Test
    @DisplayName("ADR-0122 — une traduction illisible fait échouer le démarrage, comme le français")
    void traduction_illisible() {
        assertThatThrownBy(() -> essai("/aide-essai-traduction-illisible/", ESSAI))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("/en/modules/essai.json");
    }
}
