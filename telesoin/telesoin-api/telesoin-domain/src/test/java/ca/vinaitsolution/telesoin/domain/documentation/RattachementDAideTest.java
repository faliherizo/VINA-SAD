package ca.vinaitsolution.telesoin.domain.documentation;

import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_INTERVENANT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.EcranDeNavigation;
import ca.vinaitsolution.telesoin.domain.plateforme.Surface;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("FONC-S10 — rattachement d'une section du mode d'emploi")
class RattachementDAideTest {

    private static final CleDeModule TELESURVEILLANCE = new CleDeModule("telesurveillance");
    private static final EcranDeNavigation TABLEAU_DE_BORD =
            EcranDeNavigation.web("/tableau-bord", "telesurveillance", ROLE_TS_INTERVENANT);
    private static final EcranDeNavigation ONGLET_TACHES =
            EcranDeNavigation.mobile("taches", "telesurveillance", ROLE_TS_INTERVENANT);

    @Test
    @DisplayName("une section d'écran n'est servie qu'à qui peut ouvrir cet écran")
    void sectionDEcran() {
        RattachementDAide rattachement =
                RattachementDAide.aLEcran(TELESURVEILLANCE, Surface.WEB, "/tableau-bord");

        assertThat(rattachement.porteSurUnEcran()).isTrue();
        assertThat(rattachement.estServi(cle -> true, List.of(TABLEAU_DE_BORD))).isTrue();
        assertThat(rattachement.estServi(cle -> true, List.of())).isFalse();
    }

    @Test
    @DisplayName("la surface départage un chemin web d'un onglet mobile")
    void surfaceDistingue() {
        RattachementDAide web = RattachementDAide.aLEcran(TELESURVEILLANCE, Surface.WEB, "taches");
        RattachementDAide mobile =
                RattachementDAide.aLEcran(TELESURVEILLANCE, Surface.MOBILE, "taches");

        assertThat(web.designe(ONGLET_TACHES)).isFalse();
        assertThat(mobile.designe(ONGLET_TACHES)).isTrue();
        assertThat(mobile.designe(TABLEAU_DE_BORD)).isFalse();
    }

    @Test
    @DisplayName("une section de module suit l'activation du module, non les écrans")
    void sectionDeModule() {
        RattachementDAide rattachement = RattachementDAide.auModule(TELESURVEILLANCE);

        assertThat(rattachement.porteSurUnEcran()).isFalse();
        assertThat(rattachement.estServi(TELESURVEILLANCE::equals, List.of())).isTrue();
        assertThat(rattachement.estServi(cle -> false, List.of(TABLEAU_DE_BORD))).isFalse();
    }

    @Test
    @DisplayName("un rattachement incomplet est refusé")
    void incomplet() {
        assertThatThrownBy(() -> RattachementDAide.auModule(null))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("module");
        assertThatThrownBy(() -> new RattachementDAide(TELESURVEILLANCE, Surface.WEB, null))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("surface");
        assertThatThrownBy(() -> new RattachementDAide(TELESURVEILLANCE, null, "/cohorte"))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("surface");
        assertThatThrownBy(() -> RattachementDAide.aLEcran(TELESURVEILLANCE, Surface.WEB, " "))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("chemin");
    }

    @Test
    @DisplayName("un article porte sa section et son rattachement")
    void article() {
        SectionDAide section = new SectionDAide("Tableau de bord", "Intervenante", List.of(), "Texte");
        RattachementDAide rattachement = RattachementDAide.auModule(TELESURVEILLANCE);

        assertThat(new ArticleDAide(rattachement, section).section()).isEqualTo(section);
        assertThat(new ArticleDAide(rattachement, section).langue()).isEqualTo(LangueDeLibelle.FRANCAIS);
        assertThat(new ArticleDAide(rattachement, section, new LangueDeLibelle("en")).langue().code()).isEqualTo("en");
        assertThatThrownBy(() -> new ArticleDAide(rattachement, section, null))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new ArticleDAide(null, section))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new ArticleDAide(rattachement, null))
                .isInstanceOf(RegleMetierViolee.class);
    }
}
