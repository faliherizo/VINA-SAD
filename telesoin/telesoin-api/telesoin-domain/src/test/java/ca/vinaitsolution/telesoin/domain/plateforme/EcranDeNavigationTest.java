package ca.vinaitsolution.telesoin.domain.plateforme;

import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_PILOTAGE;
import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_USAGER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Écran de navigation (US-105)")
class EcranDeNavigationTest {

    private static final CleDeModule EDUCATION = new CleDeModule("education");

    @Test
    @DisplayName("s'ouvre à qui détient au moins un de ses rôles")
    void ouverture() {
        EcranDeNavigation ecran = EcranDeNavigation.web("/fiches", "education", ROLE_TS_PILOTAGE);
        assertThat(ecran.estOuvertA(EnumSet.of(ROLE_TS_PILOTAGE, ROLE_TS_USAGER))).isTrue();
        assertThat(ecran.estOuvertA(EnumSet.of(ROLE_TS_USAGER))).isFalse();
        assertThat(ecran.surface()).isEqualTo(Surface.WEB);
        assertThat(EcranDeNavigation.mobile("fiches", "education", ROLE_TS_USAGER).surface())
                .isEqualTo(Surface.MOBILE);
    }

    @Test
    @DisplayName("ses rôles ne changent plus après la déclaration")
    void immuable() {
        Set<Role> roles = new HashSet<>(Set.of(ROLE_TS_PILOTAGE));
        EcranDeNavigation ecran = new EcranDeNavigation(Surface.WEB, "/fiches", EDUCATION, roles);
        roles.add(ROLE_TS_USAGER);
        assertThat(ecran.roles()).containsExactly(ROLE_TS_PILOTAGE);
    }

    @Test
    @DisplayName("exige surface, module, chemin, chemin web absolu et au moins un rôle")
    void invariants() {
        Set<Role> roles = Set.of(ROLE_TS_PILOTAGE);
        assertThatThrownBy(() -> new EcranDeNavigation(null, "/a", EDUCATION, roles))
                .isInstanceOf(EcranInvalide.class);
        assertThatThrownBy(() -> new EcranDeNavigation(Surface.WEB, "/a", null, roles))
                .isInstanceOf(EcranInvalide.class);
        assertThatThrownBy(() -> new EcranDeNavigation(Surface.WEB, null, EDUCATION, roles))
                .isInstanceOf(EcranInvalide.class);
        assertThatThrownBy(() -> new EcranDeNavigation(Surface.WEB, " ", EDUCATION, roles))
                .isInstanceOf(EcranInvalide.class);
        assertThatThrownBy(() -> new EcranDeNavigation(Surface.WEB, "fiches", EDUCATION, roles))
                .isInstanceOf(EcranInvalide.class)
                .hasMessageContaining("doit commencer par « / »");
        assertThatThrownBy(() -> new EcranDeNavigation(Surface.WEB, "/a", EDUCATION, null))
                .isInstanceOf(EcranInvalide.class);
        assertThatThrownBy(() -> new EcranDeNavigation(Surface.WEB, "/a", EDUCATION, Set.of()))
                .isInstanceOf(EcranInvalide.class)
                .hasMessageContaining("au moins un rôle");
        assertThat(new EcranDeNavigation(Surface.MOBILE, "fiches", EDUCATION, roles).chemin())
                .isEqualTo("fiches");
    }
}
