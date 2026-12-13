package ca.vinaitsolution.telesoin.domain.facturationusagers;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Accès au détail de la facturation des usagers (US-630, ADR-0250)")
class AccesAuDetailDeLaFacturationTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Set<String> AVEC_LA_PERMISSION = Set.of(AccesAuDetailDeLaFacturation.PERMISSION);

    @Test
    @DisplayName("l'administration qui tient la permission lit le détail")
    void administrationPermise() {
        ContexteAutorisation administration = new ContexteAutorisation("admin", ICI, Set.of(),
                EnumSet.of(Role.ROLE_TS_ADMINISTRATION), AVEC_LA_PERMISSION);
        assertThatCode(() -> AccesAuDetailDeLaFacturation.exiger(administration)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("l'exploitation de la plateforme est refusée, même si elle tient aussi la permission")
    void exploitationRefusee() {
        ContexteAutorisation exploitation = new ContexteAutorisation("vina", ICI, Set.of(),
                EnumSet.of(Role.ROLE_TS_SUPER_ADMIN, Role.ROLE_TS_ADMINISTRATION), AVEC_LA_PERMISSION);
        assertThatThrownBy(() -> AccesAuDetailDeLaFacturation.exiger(exploitation)).isInstanceOf(AccesRefuse.class)
                .hasMessageContaining("ne voit que les totaux");
    }

    @Test
    @DisplayName("sans la permission, le détail est refusé")
    void sansPermissionRefusee() {
        ContexteAutorisation intervenante = new ContexteAutorisation("inf", ICI, Set.of(),
                EnumSet.of(Role.ROLE_TS_INTERVENANT), Set.of());
        assertThatThrownBy(() -> AccesAuDetailDeLaFacturation.exiger(intervenante)).isInstanceOf(AccesRefuse.class)
                .hasMessageContaining("Permission requise absente");
    }
}
