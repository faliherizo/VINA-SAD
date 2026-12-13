package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.usager.CommandeDeRemise;
import ca.vinaitsolution.telesoin.application.usager.ConsulterLePortailDeLUsager;
import ca.vinaitsolution.telesoin.application.usager.InviterAuPortail;
import ca.vinaitsolution.telesoin.application.usager.LierUnProche;
import ca.vinaitsolution.telesoin.application.usager.ReinitialiserLeSecondFacteurDeLUsager;
import ca.vinaitsolution.telesoin.application.usager.RevoquerLInvitationAuPortail;
import ca.vinaitsolution.telesoin.domain.identite.ModeDeVerificationDIdentite;
import ca.vinaitsolution.telesoin.domain.identite.VerificationDIdentite;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.CanalDeRemise;
import ca.vinaitsolution.telesoin.domain.usager.LangueDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.NatureDInvitation;
import ca.vinaitsolution.telesoin.domain.usager.RemiseDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.RemiseDeLInvitationInvalide;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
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
    private final ReinitialiserLeSecondFacteurDeLUsager secondFacteur = mock(ReinitialiserLeSecondFacteurDeLUsager.class);
    private final FournisseurContexte fournisseur = mock(FournisseurContexte.class);
    private final HttpServletRequest requete = mock(HttpServletRequest.class);
    private final ContexteAutorisation contexte = new ContexteAutorisation("infirmiere",
            IdentifiantEtablissement.capitaleNationale(), Set.of(), Set.of());
    private final UUID dossier = UUID.randomUUID();
    private final IdentifiantUsager usager = new IdentifiantUsager(dossier);
    private final PortailDeLUsagerController controleur = new PortailDeLUsagerController(inviter, revoquer,
            consulter, lier, secondFacteur, fournisseur);

    PortailDeLUsagerControllerTest() {
        when(fournisseur.depuis(requete)).thenReturn(contexte);
    }

    @Test
    @DisplayName("la nature USAGER invite l'usager; PROCHE invite un proche avec le nom et la portée demandés")
    void invitations() {
        InviterAuPortail.InvitationRemise usagerInvite = mock(InviterAuPortail.InvitationRemise.class);
        InviterAuPortail.InvitationRemise procheInvite = mock(InviterAuPortail.InvitationRemise.class);
        when(inviter.inviterLUsager(contexte, usager, CommandeDeRemise.EN_PERSONNE)).thenReturn(usagerInvite);
        when(inviter.inviterUnProche(contexte, usager,
                new InviterAuPortail.CommandeProche("Marc Boucher", true, false, true), CommandeDeRemise.EN_PERSONNE))
                .thenReturn(procheInvite);

        assertThat(controleur.inviter(requete, dossier, new PortailDeLUsagerController.DemandeInvitation(
                NatureDInvitation.USAGER, null, false, false, false, null, null, null))).isSameAs(usagerInvite);
        assertThat(controleur.inviter(requete, dossier, new PortailDeLUsagerController.DemandeInvitation(
                NatureDInvitation.PROCHE, "Marc Boucher", true, false, true, null, null, null)))
                .isSameAs(procheInvite);
    }

    @Test
    @DisplayName("US-644 : les canaux et la langue demandés deviennent la remise; sans langue, le français")
    void remise() {
        CommandeDeRemise courrielEtLettre = new CommandeDeRemise(new RemiseDeLInvitation(CanalDeRemise.COURRIEL,
                CanalDeRemise.LETTRE), LangueDeLInvitation.ANGLAIS);
        CommandeDeRemise lettre = new CommandeDeRemise(RemiseDeLInvitation.enMainPropre(CanalDeRemise.LETTRE),
                LangueDeLInvitation.FRANCAIS);
        InviterAuPortail.InvitationRemise parCourriel = mock(InviterAuPortail.InvitationRemise.class);
        InviterAuPortail.InvitationRemise parLettre = mock(InviterAuPortail.InvitationRemise.class);
        when(inviter.inviterLUsager(contexte, usager, courrielEtLettre)).thenReturn(parCourriel);
        when(inviter.inviterLUsager(contexte, usager, lettre)).thenReturn(parLettre);

        assertThat(controleur.inviter(requete, dossier, new PortailDeLUsagerController.DemandeInvitation(
                NatureDInvitation.USAGER, null, false, false, false, CanalDeRemise.COURRIEL, CanalDeRemise.LETTRE,
                "en-CA"))).isSameAs(parCourriel);
        assertThat(controleur.inviter(requete, dossier, new PortailDeLUsagerController.DemandeInvitation(
                NatureDInvitation.USAGER, null, false, false, false, CanalDeRemise.LETTRE, CanalDeRemise.LETTRE,
                null))).isSameAs(parLettre);
    }

    @Test
    @DisplayName("US-644 : un seul canal donné est refusé, avant d'atteindre le cas d'utilisation")
    void remiseIncomplete() {
        PortailDeLUsagerController.DemandeInvitation incomplete = new PortailDeLUsagerController.DemandeInvitation(
                NatureDInvitation.USAGER, null, false, false, false, CanalDeRemise.COURRIEL, null, "fr-CA");

        assertThatThrownBy(() -> controleur.inviter(requete, dossier, incomplete))
                .isInstanceOf(RemiseDeLInvitationInvalide.class);
        verify(inviter, never()).inviterLUsager(any(), any(), any());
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
        verify(inviter, never()).inviterLUsager(any(), any(), any());
    }

    @Test
    @DisplayName("US-645 : la réémission passe la remise demandée; sans canaux, en personne et en français")
    void reemission() {
        InviterAuPortail.InvitationRemise reemise = mock(InviterAuPortail.InvitationRemise.class);
        InviterAuPortail.InvitationRemise parCourriel = mock(InviterAuPortail.InvitationRemise.class);
        when(inviter.reemettreALUsager(contexte, usager, CommandeDeRemise.EN_PERSONNE)).thenReturn(reemise);
        when(inviter.reemettreALUsager(contexte, usager, new CommandeDeRemise(new RemiseDeLInvitation(
                CanalDeRemise.COURRIEL, CanalDeRemise.LETTRE), LangueDeLInvitation.ANGLAIS))).thenReturn(parCourriel);

        assertThat(controleur.reemettre(requete, dossier, new PortailDeLUsagerController.DemandeReemission(null,
                null, null))).isSameAs(reemise);
        assertThat(controleur.reemettre(requete, dossier, new PortailDeLUsagerController.DemandeReemission(
                CanalDeRemise.COURRIEL, CanalDeRemise.LETTRE, "en"))).isSameAs(parCourriel);
    }

    @Test
    @DisplayName("US-645 : les énoncés et la réinitialisation passent au cas d'utilisation; les réponses restent masquées")
    void secondFacteur() {
        ReinitialiserLeSecondFacteurDeLUsager.Enonces enonces = new ReinitialiserLeSecondFacteurDeLUsager.Enonces(
                List.of("Nom de votre premier animal ?"));
        when(secondFacteur.enonces(contexte, usager)).thenReturn(enonces);
        PortailDeLUsagerController.DemandeReinitialisation demande = new PortailDeLUsagerController
                .DemandeReinitialisation(ModeDeVerificationDIdentite.QUESTIONS_VERIFIEES, false, List.of("Pompon"));

        assertThat(controleur.questions(requete, dossier)).isSameAs(enonces);
        controleur.reinitialiserLeSecondFacteur(requete, dossier, demande);

        verify(secondFacteur).reinitialiser(contexte, usager, new VerificationDIdentite(
                ModeDeVerificationDIdentite.QUESTIONS_VERIFIEES, false, List.of("Pompon")));
        assertThat(demande.toString()).contains("QUESTIONS_VERIFIEES").doesNotContain("Pompon");
    }
}
