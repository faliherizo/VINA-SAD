package ca.vinaitsolution.telesoin.domain.communication;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Titre de l'auteur d'un message, déduit de la session")
class RoleAuteurTest {

    private static final IdentifiantUsager USAGER = IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");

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

    @Test
    @DisplayName("US-633 : un message se lit de l'autre côté du fil — jamais par son auteur, une collègue ou le proche de l'usager")
    void seLitDeLAutreCote() {
        Message deLUsager = Message.envoyer(USAGER, new IdentifiantEtablissement("SQ-CN"),
                "louise.tremblay", Message.RoleAuteur.USAGER, "Bonjour", Instant.EPOCH);
        Message deLEquipe = Message.envoyer(USAGER, new IdentifiantEtablissement("SQ-CN"),
                "inf.tremblay", Message.RoleAuteur.INTERVENANT, "Bonjour", Instant.EPOCH);

        assertThat(deLUsager.seLitDuCoteDe(Message.RoleAuteur.INTERVENANT)).isTrue();
        assertThat(deLUsager.seLitDuCoteDe(Message.RoleAuteur.PERSONNEL_MILIEU_VIE)).isTrue();
        assertThat(deLUsager.seLitDuCoteDe(Message.RoleAuteur.USAGER)).isFalse();
        assertThat(deLUsager.seLitDuCoteDe(Message.RoleAuteur.PROCHE_AIDANT)).isFalse();
        assertThat(deLEquipe.seLitDuCoteDe(Message.RoleAuteur.USAGER)).isTrue();
        assertThat(deLEquipe.seLitDuCoteDe(Message.RoleAuteur.PROCHE_AIDANT)).isTrue();
        assertThat(deLEquipe.seLitDuCoteDe(Message.RoleAuteur.INTERVENANT)).isFalse();
    }
}
