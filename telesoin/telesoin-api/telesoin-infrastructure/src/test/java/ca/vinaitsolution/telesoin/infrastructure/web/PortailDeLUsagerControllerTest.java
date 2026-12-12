package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.usager.ConsulterLePortailDeLUsager;
import ca.vinaitsolution.telesoin.application.usager.InviterAuPortail;
import ca.vinaitsolution.telesoin.application.usager.LierUnProche;
import ca.vinaitsolution.telesoin.application.usager.RevoquerLInvitationAuPortail;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.NatureDInvitation;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Le point d'entrée du portail de l'usager aiguille chaque demande vers son cas d'utilisation (US-642). */
@DisplayName("Point d'entrée du portail de l'usager (US-642)")
class PortailDeLUsagerControllerTest {

    private final InviterAuPortail inviter = mock(InviterAuPortail.class);
    private final RevoquerLInvitationAuPortail revoquer = mock(RevoquerLInvitationAuPortail.class);
    private final ConsulterLePortailDeLUsager consulter = mock(ConsulterLePortailDeLUsager.class);
    private final LierUnProche lier = mock(LierUnProche.class);
    private final FournisseurContexte fournisseur = mock(FournisseurContexte.class);
    private final HttpServletRequest requete = mock(HttpServletRequest.class);
    private final ContexteAutorisation contexte = new ContexteAutorisation("infirmiere",
            IdentifiantEtablissement.capitaleNationale(), Set.of(), Set.of());
    private final UUID dossier = UUID.randomUUID();
    private final IdentifiantUsager usager = new IdentifiantUsager(dossier);
    private final PortailDeLUsagerController controleur = new PortailDeLUsagerController(inviter, revoquer,
            consulter, lier, fournisseur);

    PortailDeLUsagerControllerTest() {
        when(fournisseur.depuis(requete)).thenReturn(contexte);
    }

    @Test
    @DisplayName("la nature USAGER invite l'usager; PROCHE invite un proche avec le nom et la portée demandés")
    void invitations() {
        InviterAuPortail.InvitationRemise usagerInvite = mock(InviterAuPortail.InvitationRemise.class);
        InviterAuPortail.InvitationRemise procheInvite = mock(InviterAuPortail.InvitationRemise.class);
        when(inviter.inviterLUsager(contexte, usager)).thenReturn(usagerInvite);
        when(inviter.inviterUnProche(contexte, usager,
                new InviterAuPortail.CommandeProche("Marc Boucher", true, false, true))).thenReturn(procheInvite);

        assertThat(controleur.inviter(requete, dossier, new PortailDeLUsagerController.DemandeInvitation(
                NatureDInvitation.USAGER, null, false, false, false))).isSameAs(usagerInvite);
        assertThat(controleur.inviter(requete, dossier, new PortailDeLUsagerController.DemandeInvitation(
                NatureDInvitation.PROCHE, "Marc Boucher", true, false, true))).isSameAs(procheInvite);
    }

    @Test
    @DisplayName("la consultation, la révocation, la liaison et la déliaison passent au cas d'utilisation")
    void autresActes() {
        ConsulterLePortailDeLUsager.VuePortail vue = mock(ConsulterLePortailDeLUsager.VuePortail.class);
        when(consulter.consulter(contexte, usager)).thenReturn(vue);
        UUID invitation = UUID.randomUUID();
        UUID consentement = UUID.randomUUID();
        when(lier.lier(contexte, usager, new LierUnProche.CommandeLiaison("marc.boucher", true, true, false)))
                .thenReturn(consentement);

        assertThat(controleur.portail(requete, dossier)).isSameAs(vue);
        controleur.revoquer(requete, dossier, invitation);
        assertThat(controleur.lier(requete, dossier, new PortailDeLUsagerController.DemandeLiaison("marc.boucher",
                true, true, false))).isEqualTo(new PortailDeLUsagerController.Liaison(consentement.toString()));
        controleur.delier(requete, dossier, consentement);

        verify(revoquer).revoquer(contexte, usager, invitation);
        verify(lier).delier(contexte, usager, consentement);
        verify(inviter, never()).inviterLUsager(any(), any());
    }
}
