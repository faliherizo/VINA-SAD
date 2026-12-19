package ca.vinaitsolution.telesoin.infrastructure.assistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.documentation.ArticleDAide;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.util.List;
import java.util.stream.Stream;

/** Étapes de « Mode d'emploi dans la langue choisie » (US-487, CE-01 à CE-03). */
public class EtapesDuModeDEmploiTraduit {

    private static final List<CleDeModule> MODULES = Stream.of("plateforme", "telesurveillance", "usager",
            "objets-connectes").map(CleDeModule::new).toList();

    private DepotAideRessource depot;
    private List<ArticleDAide> lus;

    @Etantdonné("le mode d'emploi livré")
    public void livre() {
        depot = new DepotAideRessource(JsonMapper.builderWithJackson2Defaults().build(), MODULES, List.of(new LangueDeLibelle("en")));
    }

    @Quand("on le lit en {string}")
    public void lireEn(String langue) {
        lus = depot.articles(new LangueDeLibelle(langue));
    }

    @Alors("la section de l'écran {string} s'intitule {string}")
    public void sectionDeLEcran(String chemin, String titre) {
        assertThat(lus).filteredOn(article -> chemin.equals(article.rattachement().ecran()))
                .singleElement().satisfies(article -> assertThat(article.section().titre()).isEqualTo(titre));
    }

    @Alors("chaque section se déclare en {string}")
    public void langue(String langue) {
        assertThat(lus).extracting(article -> article.langue().code()).containsOnly(langue);
    }

    @Alors("ses rattachements sont ceux du français, dans le même ordre")
    public void memesRattachements() {
        assertThat(lus).extracting(ArticleDAide::rattachement)
                .containsExactlyElementsOf(depot.articles().stream().map(ArticleDAide::rattachement).toList());
    }
}
