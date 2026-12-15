package ca.vinaitsolution.telesoin.application.plateforme.vhp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.AccesVhpRefuse;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.LocataireVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.RattachementsVhp;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Garde du module SAD : VHP n'ouvre ou ne ferme qu'aux établissements rattachés (US-639)")
class GardeDuModuleVhpTest {

    private static final IdentifiantEtablissement RATTACHE = new IdentifiantEtablissement("SQ-CN");
    private static final IdentifiantEtablissement LIBRE = new IdentifiantEtablissement("SQ-AT");
    private static final LocataireVhp TENANT =
            new LocataireVhp(UUID.fromString("0d5f3c52-8c44-4a43-9d0e-2f6f0f6f1a01"));
    private static final Set<Role> INTERVENANT = Set.of(Role.ROLE_TS_INTERVENANT);

    private final PlateformeVhpEnMemoire plateforme = new PlateformeVhpEnMemoire();
    private final GardeDuModuleVhp garde =
            new GardeDuModuleVhp(new RattachementsVhp(Map.of(RATTACHE, TENANT)), plateforme);

    @Test
    @DisplayName("le module actif laisse passer, le module inactif refuse et dit à qui s'adresser")
    void actifPuisInactif() {
        plateforme.activer(TENANT);
        assertThatCode(() -> garde.exigerOuvert(RATTACHE, INTERVENANT)).doesNotThrowAnyException();

        plateforme.desactiver(TENANT);
        assertThatThrownBy(() -> garde.exigerOuvert(RATTACHE, INTERVENANT))
                .isInstanceOf(AccesRefuse.class)
                .isInstanceOfSatisfying(AccesVhpRefuse.class, refus -> assertThat(refus.estPassager()).isFalse());
    }

    @Test
    @DisplayName("une panne refuse l'accès, même au module activé, et invite à réessayer")
    void panne() {
        plateforme.activer(TENANT);
        plateforme.enPanne(true);

        assertThatThrownBy(() -> garde.exigerOuvert(RATTACHE, INTERVENANT))
                .isInstanceOfSatisfying(AccesVhpRefuse.class, refus -> assertThat(refus.estPassager()).isTrue());
    }

    @Test
    @DisplayName("un établissement non rattaché passe sans que VHP soit interrogée, panne ou non")
    void nonRattache() {
        plateforme.enPanne(true);

        assertThatCode(() -> garde.exigerOuvert(LIBRE, INTERVENANT)).doesNotThrowAnyException();
        assertThat(plateforme.lectures()).isZero();
    }

    @Test
    @DisplayName("le compte d'exploitation passe toujours : une panne de VHP ne l'enferme pas dehors")
    void exploitation() {
        plateforme.enPanne(true);

        assertThatCode(() -> garde.exigerOuvert(RATTACHE, Set.of(Role.ROLE_TS_SUPER_ADMIN)))
                .doesNotThrowAnyException();
        assertThat(plateforme.lectures()).isZero();
    }

    @Test
    @DisplayName("aucun autre rôle n'échappe au contrôle")
    void aucunAutreRoleNEchappe() {
        plateforme.enPanne(true);

        assertThatThrownBy(() -> garde.exigerOuvert(RATTACHE,
                EnumSet.complementOf(EnumSet.of(Role.ROLE_TS_SUPER_ADMIN)))).isInstanceOf(AccesVhpRefuse.class);
        assertThatThrownBy(() -> garde.exigerOuvert(RATTACHE, Set.of())).isInstanceOf(AccesVhpRefuse.class);
    }

    @Test
    @DisplayName("éteinte, la garde laisse passer tout établissement")
    void eteinte() {
        assertThatCode(() -> GardeDuModuleVhp.eteinte().exigerOuvert(RATTACHE, INTERVENANT))
                .doesNotThrowAnyException();
    }
}
