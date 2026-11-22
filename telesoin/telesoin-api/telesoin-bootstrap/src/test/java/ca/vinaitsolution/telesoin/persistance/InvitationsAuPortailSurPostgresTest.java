package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotInvitationsAuPortail;
import ca.vinaitsolution.telesoin.domain.partenaire.InvitationAuPortail;
import ca.vinaitsolution.telesoin.domain.partenaire.NatureDAvis;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Invitations au portail partenaire sur PostgreSQL (critère 8.6, ADR-0059, Liquibase 103) : seuls les avis d'une
 * invitation remise comptent comme signalés, l'instant de chaque avis survit à l'aller-retour, et la base refuse
 * qu'on réécrive ce qui a été envoyé.
 */
@DisplayName("Invitations au portail partenaire sur PostgreSQL (critère 8.6, Liquibase 103)")
class InvitationsAuPortailSurPostgresTest extends SurPostgresReel {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();

    @Autowired private DepotInvitationsAuPortail invitations;
    @Autowired private JdbcTemplate jdbc;

    @Test
    @DisplayName("les avis d'une invitation remise sont signalés; ceux d'une invitation rejetée restent à signaler")
    void signales() {
        UUID partenaire = UUID.randomUUID();
        Instant maintenant = Instant.now().truncatedTo(ChronoUnit.MICROS);
        InvitationAuPortail.CleDAvis demande = new InvitationAuPortail.CleDAvis(NatureDAvis.NOUVELLE_DEMANDE,
                UUID.randomUUID(), maintenant.minusSeconds(3600));
        InvitationAuPortail.CleDAvis message = new InvitationAuPortail.CleDAvis(NatureDAvis.MESSAGE_RECU,
                UUID.randomUUID(), maintenant.minusSeconds(60));

        invitations.consigner(new InvitationAuPortail(UUID.randomUUID(), ICI, partenaire, "accueil@eesad.ca",
                Set.of(demande), maintenant, true));
        invitations.consigner(new InvitationAuPortail(UUID.randomUUID(), ICI, partenaire, "accueil@eesad.ca",
                Set.of(message), maintenant, false));

        assertThat(invitations.signales(ICI, partenaire)).containsExactly(demande);
        assertThat(invitations.signales(ICI, UUID.randomUUID())).isEmpty();
        assertThat(invitations.signales(IdentifiantEtablissement.abitibiTemiscamingue(), partenaire)).isEmpty();
    }

    @Test
    @DisplayName("en ajout seul : ni l'invitation ni ses avis ne se modifient ni ne s'effacent")
    void ajoutSeul() {
        UUID invitation = UUID.randomUUID();
        invitations.consigner(new InvitationAuPortail(invitation, ICI, UUID.randomUUID(), "accueil@eesad.ca",
                Set.of(new InvitationAuPortail.CleDAvis(NatureDAvis.FIN_D_ENTENTE, UUID.randomUUID(),
                        Instant.now())), Instant.now(), false));

        assertThatThrownBy(() -> jdbc.update("update invitation_au_portail set remise = true where identifiant = ?",
                invitation)).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("delete from invitation_au_portail_avis where invitation_id = ?",
                invitation)).hasMessageContaining("ajout seul");
    }
}
