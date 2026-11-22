package ca.vinaitsolution.telesoin.domain.partenaire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Invitation au portail partenaire (critère 8.6, ADR-0059) : un texte fixe, sans rien de clinique, et un même avis
 * n'en déclenche jamais deux.
 */
@DisplayName("Invitation au portail partenaire (critère 8.6)")
class InvitationAuPortailTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-03-01T15:00:00Z");
    private static final UUID PARTENAIRE = UUID.randomUUID();
    private static final UUID ORIENTATION = UUID.randomUUID();
    private static final UUID MANDAT = UUID.randomUUID();
    private static final FilDesAvis.Avis DEMANDE = new FilDesAvis.Avis(NatureDAvis.NOUVELLE_DEMANDE,
            MAINTENANT.minusSeconds(3600), ORIENTATION);
    private static final FilDesAvis.Avis MESSAGE = new FilDesAvis.Avis(NatureDAvis.MESSAGE_RECU,
            MAINTENANT.minusSeconds(60), MANDAT);

    private static InvitationAuPortail invitation(Set<InvitationAuPortail.CleDAvis> avis) {
        return new InvitationAuPortail(UUID.randomUUID(), ICI, PARTENAIRE, "accueil@cooperative.example", avis,
                MAINTENANT, false);
    }

    @Test
    @DisplayName("sans invitation remise, tout le fil est à signaler; ensuite, seul ce qui est nouveau")
    void aSignaler() {
        assertThat(InvitationAuPortail.aSignaler(List.of(DEMANDE, MESSAGE), Set.of())).hasValueSatisfying(
                cles -> assertThat(cles).containsExactly(InvitationAuPortail.CleDAvis.de(DEMANDE),
                        InvitationAuPortail.CleDAvis.de(MESSAGE)));
        assertThat(InvitationAuPortail.aSignaler(List.of(DEMANDE, MESSAGE),
                Set.of(InvitationAuPortail.CleDAvis.de(DEMANDE)))).hasValueSatisfying(
                cles -> assertThat(cles).containsExactly(InvitationAuPortail.CleDAvis.de(MESSAGE)));
        assertThat(InvitationAuPortail.aSignaler(List.of(DEMANDE), Set.of(InvitationAuPortail.CleDAvis.de(DEMANDE))))
                .isEmpty();
        assertThat(InvitationAuPortail.aSignaler(List.of(), Set.of())).isEmpty();
    }

    @Test
    @DisplayName("un second message sur le même mandat est un avis nouveau : la clé porte son instant")
    void secondMessage() {
        FilDesAvis.Avis second = new FilDesAvis.Avis(NatureDAvis.MESSAGE_RECU, MAINTENANT, MANDAT);
        assertThat(InvitationAuPortail.aSignaler(List.of(MESSAGE, second),
                Set.of(InvitationAuPortail.CleDAvis.de(MESSAGE)))).hasValueSatisfying(
                cles -> assertThat(cles).containsExactly(InvitationAuPortail.CleDAvis.de(second)));
    }

    @Test
    @DisplayName("le texte est fixe et ne nomme ni demande, ni usager, ni mandat")
    void texteNeutre() {
        assertThat(InvitationAuPortail.MESSAGE).isEqualTo("Du nouveau vous attend sur votre portail partenaire.");
        InvitationAuPortail invitation = invitation(Set.of(InvitationAuPortail.CleDAvis.de(DEMANDE)));
        assertThat(invitation.remise()).isFalse();
        assertThat(invitation.avecLeResultat(true).remise()).isTrue();
        assertThat(invitation.avecLeResultat(true).avis()).isEqualTo(invitation.avis());
    }

    @Test
    @DisplayName("une invitation nomme son partenaire, son courriel et au moins un avis")
    void invariants() {
        Set<InvitationAuPortail.CleDAvis> avis = Set.of(InvitationAuPortail.CleDAvis.de(DEMANDE));
        assertThatThrownBy(() -> new InvitationAuPortail(null, ICI, PARTENAIRE, "a@b.example", avis, MAINTENANT,
                false)).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("établissement");
        assertThatThrownBy(() -> new InvitationAuPortail(UUID.randomUUID(), null, PARTENAIRE, "a@b.example", avis,
                MAINTENANT, false)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new InvitationAuPortail(UUID.randomUUID(), ICI, null, "a@b.example", avis,
                MAINTENANT, false)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new InvitationAuPortail(UUID.randomUUID(), ICI, PARTENAIRE, "a@b.example", avis,
                null, false)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new InvitationAuPortail(UUID.randomUUID(), ICI, PARTENAIRE, null, avis, MAINTENANT,
                false)).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("courriel");
        assertThatThrownBy(() -> new InvitationAuPortail(UUID.randomUUID(), ICI, PARTENAIRE, " ", avis, MAINTENANT,
                false)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> invitation(null)).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("au moins un avis");
        assertThatThrownBy(() -> invitation(Set.of())).isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("une clé d'avis nomme sa nature, sa référence et son instant")
    void cle() {
        assertThatThrownBy(() -> new InvitationAuPortail.CleDAvis(null, MANDAT, MAINTENANT))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new InvitationAuPortail.CleDAvis(NatureDAvis.MESSAGE_RECU, null, MAINTENANT))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new InvitationAuPortail.CleDAvis(NatureDAvis.MESSAGE_RECU, MANDAT, null))
                .isInstanceOf(NullPointerException.class);
    }
}
