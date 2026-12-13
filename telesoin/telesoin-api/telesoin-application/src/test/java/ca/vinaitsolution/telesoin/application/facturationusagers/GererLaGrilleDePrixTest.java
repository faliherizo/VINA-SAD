package ca.vinaitsolution.telesoin.application.facturationusagers;

import static ca.vinaitsolution.telesoin.application.facturationusagers.MondeDeLaFacturation.ADMINISTRATION_ICI;
import static ca.vinaitsolution.telesoin.application.facturationusagers.MondeDeLaFacturation.EXPLOITATION;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.facturationusagers.GererLaGrilleDePrix.SaisieDeGrille;
import ca.vinaitsolution.telesoin.application.facturationusagers.GererLaGrilleDePrix.SaisieDePrix;
import ca.vinaitsolution.telesoin.application.facturationusagers.GererLaGrilleDePrix.VueDesGrilles;
import ca.vinaitsolution.telesoin.domain.facturationusagers.ModeleDeLicence;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Grille de prix saisie par l'exploitation, en versions (US-630, items 5 à 12)")
class GererLaGrilleDePrixTest {

    private final MondeDeLaFacturation monde = new MondeDeLaFacturation();
    private final GererLaGrilleDePrix grille = monde.grille;

    private static SaisieDeGrille usagers(String coutLongTerme) {
        return new SaisieDeGrille(ModeleDeLicence.USAGERS, List.of(new SaisieDePrix(11, 1, coutLongTerme, 3715L),
                new SaisieDePrix(12, 1, "60", 1412L)), 85);
    }

    @Test
    @DisplayName("sans saisie, aucune grille; chaque saisie ajoute une version, la plus récente en vigueur")
    void versions() {
        assertThat(grille.consulter(EXPLOITATION, "SQ-CN").enVigueur()).isNull();

        grille.definir(EXPLOITATION, "SQ-CN", usagers("120"));
        VueDesGrilles vue = grille.definir(EXPLOITATION, "SQ-CN", usagers("123.60"));

        assertThat(vue.enVigueur().version()).isEqualTo(2);
        assertThat(vue.enVigueur().modele()).isEqualTo("USAGERS");
        assertThat(vue.enVigueur().seuilDAlerte()).isEqualTo(85);
        assertThat(vue.enVigueur().saisiePar()).isEqualTo("vina");
        assertThat(vue.enVigueur().prix()).extracting(GererLaGrilleDePrix.VueDePrix::coutUnitaireAnnuel)
                .containsExactly("123.60", "60.00");
        assertThat(vue.versions()).extracting(GererLaGrilleDePrix.VueDeGrille::version).containsExactly(2, 1);
        assertThat(vue.versions().get(1).prix().get(0).coutUnitaireAnnuel()).isEqualTo("120.00");
    }

    @Test
    @DisplayName("refuse un modèle absent, un item inconnu, un item d'un autre modèle, un prix illisible")
    void refus() {
        assertThatThrownBy(() -> grille.definir(EXPLOITATION, "SQ-CN", new SaisieDeGrille(null, List.of(), 80)))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("modèle de licence");
        assertThatThrownBy(() -> grille.definir(EXPLOITATION, "SQ-CN", null)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> grille.definir(EXPLOITATION, "SQ-CN", new SaisieDeGrille(ModeleDeLicence.USAGERS,
                List.of(new SaisieDePrix(4, 1, "1", null)), 80))).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("item 4");
        assertThatThrownBy(() -> grille.definir(EXPLOITATION, "SQ-CN", new SaisieDeGrille(ModeleDeLicence.USAGERS,
                List.of(new SaisieDePrix(5, 1, "1", null)), 80))).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> grille.definir(EXPLOITATION, "SQ-CN", usagers("1,5")))
                .isInstanceOf(RegleMetierViolee.class);
        assertThat(grille.definir(EXPLOITATION, "SQ-CN", new SaisieDeGrille(ModeleDeLicence.UTILISATEURS, null, 80))
                .enVigueur().prix()).isEmpty();
    }

    @Test
    @DisplayName("refus par défaut hors de l'exploitation; établissement inconnu introuvable")
    void acces() {
        assertThatThrownBy(() -> grille.consulter(ADMINISTRATION_ICI, "SQ-CN")).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> grille.definir(ADMINISTRATION_ICI, "SQ-CN", usagers("1")))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> grille.consulter(EXPLOITATION, "SQ-XX")).isInstanceOf(RessourceIntrouvable.class);
    }
}
