package ca.vinaitsolution.telesoin.domain.identite;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.MotifDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.Arrays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * US-641 (ADR-0244) — le rôle d'usager ne s'obtient qu'à l'activation d'une invitation : l'écran des comptes ne
 * connaît pas la fiche à laquelle le compte se rattache.
 */
@DisplayName("Compte de l'usager par invitation (US-641)")
class CompteDUsagerParInvitationTest {

    @Test
    @DisplayName("seul le rôle d'usager s'obtient par invitation; le proche aidant, dont le compte est l'identité, non")
    void seulLUsager() {
        assertThat(Arrays.stream(Role.values()).filter(Role::sObtientParInvitation))
                .containsExactly(Role.ROLE_TS_USAGER);
        assertThat(Role.ROLE_TS_PROCHE.sObtientParInvitation()).isFalse();
    }

    @Test
    @DisplayName("le refus est une règle métier traduisible, qui dit par où le compte s'ouvre")
    void refusTraduisible() {
        CompteDUsagerParInvitation refus = new CompteDUsagerParInvitation();

        assertThat(refus).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("invitation à usage unique");
        assertThat(refus.motif()).map(MotifDeRefus::cle)
                .contains("refus.domaine.identite.compte-usager-s-ouvre-par-invitation");
    }
}
