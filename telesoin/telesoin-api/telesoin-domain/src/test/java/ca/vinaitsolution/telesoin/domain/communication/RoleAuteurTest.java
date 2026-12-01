package ca.vinaitsolution.telesoin.domain.communication;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Titre de l'auteur d'un message, déduit de la session")
class RoleAuteurTest {

    private static ContexteAutorisation de(Role... roles) {
        return new ContexteAutorisation("essai", new IdentifiantEtablissement("SQ-CN"), Set.of(),
                roles.length == 0 ? EnumSet.noneOf(Role.class) : EnumSet.copyOf(Set.of(roles)));
    }

    @Test
    @DisplayName("l'usager, le proche, le milieu de vie; tout autre écrit comme intervenant")
    void deduitDeLaSession() {
        assertThat(Message.RoleAuteur.de(de(Role.ROLE_TS_USAGER))).isEqualTo(Message.RoleAuteur.USAGER);
        assertThat(Message.RoleAuteur.de(de(Role.ROLE_TS_PROCHE))).isEqualTo(Message.RoleAuteur.PROCHE_AIDANT);
        assertThat(Message.RoleAuteur.de(de(Role.ROLE_TS_MILIEU_VIE)))
                .isEqualTo(Message.RoleAuteur.PERSONNEL_MILIEU_VIE);
        assertThat(Message.RoleAuteur.de(de(Role.ROLE_TS_INTERVENANT))).isEqualTo(Message.RoleAuteur.INTERVENANT);
        assertThat(Message.RoleAuteur.de(de())).isEqualTo(Message.RoleAuteur.INTERVENANT);
    }

    @Test
    @DisplayName("US-567 : la messagerie avec l'usager concerne l'usager et son proche, non le milieu de vie ni l'équipe")
    void messagerieAvecLUsager() {
        assertThat(Message.RoleAuteur.USAGER.estLUsagerOuSonProche()).isTrue();
        assertThat(Message.RoleAuteur.PROCHE_AIDANT.estLUsagerOuSonProche()).isTrue();
        assertThat(Message.RoleAuteur.PERSONNEL_MILIEU_VIE.estLUsagerOuSonProche()).isFalse();
        assertThat(Message.RoleAuteur.INTERVENANT.estLUsagerOuSonProche()).isFalse();
    }
}
