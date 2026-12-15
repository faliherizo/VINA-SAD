package ca.vinaitsolution.telesoin.domain.plateforme.vhp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("Manifeste du module SAD : les règles du catalogue VHP (US-639)")
class ManifesteVhpTest {

    private static final ManifesteVhp.Identite SAD = new ManifesteVhp.Identite("SAD", "module.sad.nom", "0.1.0");
    private static final String ENTREE = "sad.module.acceder";

    private static FonctionnaliteVhp fonctionnalite(String code) {
        return new FonctionnaliteVhp(code, "module.x.libelle", false, true);
    }

    private static SectionVhp section(String code, String permission, String fonctionnalite) {
        return new SectionVhp(code, "sad.section.x", "/administration", permission, Optional.ofNullable(fonctionnalite));
    }

    private static ManifesteVhp manifeste(List<FonctionnaliteVhp> fonctionnalites, List<SectionVhp> sections,
                                          String... permissions) {
        return new ManifesteVhp(SAD, fonctionnalites, new TreeSet<>(Arrays.asList(permissions)), sections);
    }

    @Test
    @DisplayName("un manifeste cohérent se lit tel qu'il a été déclaré, et ne se modifie plus")
    void coherent() {
        ManifesteVhp manifeste = manifeste(List.of(fonctionnalite("SAD.A"), fonctionnalite("SAD.A.B")),
                List.of(section("socle", ENTREE, null), section("a", "sad.a.lire", "SAD.A.B")), ENTREE, "sad.a.lire");

        assertThat(manifeste.identite().permissionDEntree()).isEqualTo(ENTREE);
        assertThat(manifeste.permissions()).containsExactly("sad.a.lire", ENTREE);
        assertThat(manifeste.fonctionnalites()).hasSize(2);
        assertThat(manifeste.sections()).hasSize(2);
        assertThatThrownBy(() -> manifeste.permissions().add("sad.b.lire"))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"sad", "S", "SAD-1", "SADSADSADSADSADSA"})
    @DisplayName("un code de module hors règle est refusé")
    void codeDeModule(String code) {
        assertThatThrownBy(() -> new ManifesteVhp.Identite(code, "nom", "1.0.0"))
                .isInstanceOf(ManifesteVhpInvalide.class).hasMessageContaining("code de module");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"1.0", "0.1.0-SNAPSHOT", "01.0.0", "1.0.0.0", "v1.0.0"})
    @DisplayName("seule une version MAJEUR.MINEUR.CORRECTIF est admise")
    void version(String version) {
        assertThatThrownBy(() -> new ManifesteVhp.Identite("SAD", "nom", version))
                .isInstanceOf(ManifesteVhpInvalide.class).hasMessageContaining("MAJEUR.MINEUR.CORRECTIF");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = " ")
    @DisplayName("module, fonctionnalité et section portent la clé de leur libellé")
    void clesDeLibelle(String cle) {
        assertThatThrownBy(() -> new ManifesteVhp.Identite("SAD", cle, "1.0.0"))
                .isInstanceOf(ManifesteVhpInvalide.class).hasMessageContaining("sans clé de libellé");
        assertThatThrownBy(() -> new FonctionnaliteVhp("SAD.A", cle, false, false))
                .isInstanceOf(ManifesteVhpInvalide.class).hasMessageContaining("SAD.A sans clé");
        assertThatThrownBy(() -> new SectionVhp("a", cle, "/a", ENTREE, Optional.empty()))
                .isInstanceOf(ManifesteVhpInvalide.class).hasMessageContaining("section a sans clé");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"SAD", "SAD.a", "SAD.A.B.C.D", "SAD.A-B"})
    @DisplayName("un code de fonctionnalité hors règle est refusé")
    void codeDeFonctionnalite(String code) {
        assertThatThrownBy(() -> fonctionnalite(code)).isInstanceOf(ManifesteVhpInvalide.class)
                .hasMessageContaining("code de fonctionnalité");
    }

    @Test
    @DisplayName("une fonctionnalité déclarée deux fois, d'un autre module ou sans son parent fait refuser le tout")
    void fonctionnalitesIncoherentes() {
        assertThatThrownBy(() -> manifeste(List.of(fonctionnalite("SAD.A"), fonctionnalite("SAD.A")), List.of(), ENTREE))
                .hasMessageContaining("SAD.A déclaré deux fois");
        assertThatThrownBy(() -> manifeste(List.of(fonctionnalite("GMF.A")), List.of(), ENTREE))
                .hasMessageContaining("d'un autre module : GMF.A");
        assertThatThrownBy(() -> manifeste(List.of(fonctionnalite("SAD.A.B")), List.of(), ENTREE))
                .hasMessageContaining("parent de SAD.A.B non déclaré");
    }

    @Test
    @DisplayName("la permission d'entrée est exigée, et chaque permission a trois segments sous le préfixe du module")
    void permissions() {
        assertThatThrownBy(() -> manifeste(List.of(), List.of(), "sad.a.lire"))
                .hasMessageContaining("permission d'entrée sad.module.acceder absente");
        assertThatThrownBy(() -> manifeste(List.of(), List.of(), ENTREE, "sad.a"))
                .hasMessageContaining("permission « sad.a »");
        assertThatThrownBy(() -> manifeste(List.of(), List.of(), ENTREE, "gmf.a.lire"))
                .hasMessageContaining("permission « gmf.a.lire »");
    }

    @Test
    @DisplayName("une section ne s'ouvre que par ce que le manifeste déclare, et une seule fois")
    void sections() {
        assertThatThrownBy(() -> manifeste(List.of(), List.of(section("a", "sad.a.lire", null)), ENTREE))
                .hasMessageContaining("section a ouverte par une permission non déclarée");
        assertThatThrownBy(() -> manifeste(List.of(), List.of(section("a", ENTREE, "SAD.A")), ENTREE))
                .hasMessageContaining("section a liée à une fonctionnalité non déclarée");
        assertThatThrownBy(() -> manifeste(List.of(),
                List.of(section("a", ENTREE, null), section("a", ENTREE, null)), ENTREE))
                .hasMessageContaining("a déclaré deux fois");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"A", "1a", "a_b"})
    @DisplayName("un code de section hors règle est refusé")
    void codeDeSection(String code) {
        assertThatThrownBy(() -> section(code, ENTREE, null)).isInstanceOf(ManifesteVhpInvalide.class)
                .hasMessageContaining("code de section");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"administration", "/", "/a/", "/../x", "https://ailleurs.exemple"})
    @DisplayName("un chemin de section reste relatif au module")
    void cheminDeSection(String chemin) {
        assertThatThrownBy(() -> new SectionVhp("a", "cle", chemin, ENTREE, Optional.empty()))
                .isInstanceOf(ManifesteVhpInvalide.class).hasMessageContaining("chemin");
    }
}
