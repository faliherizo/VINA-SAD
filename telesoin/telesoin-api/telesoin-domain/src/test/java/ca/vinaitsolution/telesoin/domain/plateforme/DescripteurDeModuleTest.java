package ca.vinaitsolution.telesoin.domain.plateforme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Ce qu'un module déclare : permissions, référentiels, réglages (DYN-SA-04, DYN-SA-05)")
class DescripteurDeModuleTest {

    private static DescripteurDeModule education() {
        return DescripteurDeModule.declarer("education", "1", Set.of(), Set.of("education"), false);
    }

    @Test
    @DisplayName("préfixe ses permissions de sa clé, et cumule les déclarations")
    void declarations() {
        DescripteurDeModule module = education()
                .avecPermissions("fiches.publier")
                .avecPermissions("fiches.remettre")
                .avecReferentiels("theme-educatif")
                .avecReferentiels("public-cible")
                .avecConfiguration(ChampDeConfiguration.booleen("remiseAutomatique", false));

        assertThat(module.permissions()).containsExactly("education.fiches.publier", "education.fiches.remettre");
        assertThat(module.referentiels()).containsExactly("public-cible", "theme-educatif");
        assertThat(module.configuration().champ("remiseAutomatique")).isPresent();
        assertThat(education().configuration().champs()).isEmpty();
        assertThatThrownBy(() -> module.permissions().add("x")).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> module.referentiels().add("x")).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    @DisplayName("refuse une permission qui n'appartient pas au module")
    void permissionEtrangere() {
        DescripteurDeModule base = education();
        assertThatThrownBy(() -> new DescripteurDeModule(base.cle(), "1", "l", null, new TreeSet<>(Set.of("e")),
                false, new TreeSet<>(Set.of("usager.inscrire")), null, null, null, false))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("préfixée de « education. »");
        assertThatThrownBy(() -> new DescripteurDeModule(base.cle(), "1", "l", null, new TreeSet<>(Set.of("e")),
                false, new TreeSet<>(Set.of("education.")), null, null, null, false))
                .isInstanceOf(RegleMetierViolee.class);
    }
}
