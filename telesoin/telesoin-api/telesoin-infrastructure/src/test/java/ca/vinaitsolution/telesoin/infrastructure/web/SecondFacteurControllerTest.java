package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.identite.GererLeSecondFacteur;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;

@DisplayName("Second facteur : sous l'identifiant de connexion de la session (US-643)")
class SecondFacteurControllerTest {

    private final GererLeSecondFacteur gerer = mock(GererLeSecondFacteur.class);
    private final FournisseurContexte fournisseur = mock(FournisseurContexte.class);
    private final SecondFacteurController controleur = new SecondFacteurController(gerer, fournisseur);
    private final MockHttpServletRequest requete = new MockHttpServletRequest();

    private ContexteAutorisation contexteDe(String identifiant) {
        return new ContexteAutorisation(identifiant, IdentifiantEtablissement.capitaleNationale(), Set.of(),
                Set.of(Role.ROLE_TS_USAGER), Set.of("usager.portail"));
    }

    private ContexteAutorisation transmis() {
        ArgumentCaptor<ContexteAutorisation> contexte = ArgumentCaptor.forClass(ContexteAutorisation.class);
        verify(gerer).etat(contexte.capture());
        return contexte.getValue();
    }

    @Test
    @DisplayName("l'usager, connu du domaine par l'UUID de sa fiche, inscrit son facteur sous son compte")
    void usager() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("telesoin.session.compte", "u7kq-3mpx-9w");
        requete.setSession(session);
        when(fournisseur.depuis(requete)).thenReturn(contexteDe("00000643-0000-4000-8000-000000000001"));
        when(gerer.etat(any())).thenReturn(new GererLeSecondFacteur.EtatDuFacteur(false, false, 0));

        controleur.etat(requete);

        ContexteAutorisation contexte = transmis();
        assertThat(contexte.identifiantUtilisateur()).isEqualTo("u7kq-3mpx-9w");
        assertThat(contexte.roles()).containsExactly(Role.ROLE_TS_USAGER);
        assertThat(contexte.permissions()).containsExactly("usager.portail");
    }

    @Test
    @DisplayName("le personnel, et toute requête sans session, gardent leur contexte")
    void personnel() {
        ContexteAutorisation contexte = contexteDe("inf.julie");
        when(fournisseur.depuis(requete)).thenReturn(contexte);

        controleur.etat(requete);
        assertThat(transmis()).isSameAs(contexte);

        MockHttpSession session = new MockHttpSession();
        session.setAttribute("telesoin.session.compte", "inf.julie");
        requete.setSession(session);
        controleur.renouvelerLesCodesDeSecours(requete);
        verify(gerer).renouvelerLesCodesDeSecours(contexte);
    }

    @Test
    @DisplayName("chaque adresse — amorce, confirmation, retraits — agit sous le compte de connexion de la session")
    void toutesLesAdresses() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("telesoin.session.compte", "u7kq-3mpx-9w");
        requete.setSession(session);
        when(fournisseur.depuis(requete)).thenReturn(contexteDe("00000643-0000-4000-8000-000000000001"));
        ArgumentCaptor<ContexteAutorisation> contexte = ArgumentCaptor.forClass(ContexteAutorisation.class);

        controleur.amorcer(requete);
        controleur.confirmer(requete, new SecondFacteurController.DemandeConfirmation("123456"));
        controleur.retirer(requete);
        controleur.retirerPourAutrui(requete, "autre.compte");

        verify(gerer).amorcer(contexte.capture());
        verify(gerer).confirmer(contexte.capture(), org.mockito.ArgumentMatchers.eq("123456"));
        verify(gerer).retirer(contexte.capture());
        verify(gerer).retirerPourAutrui(contexte.capture(), org.mockito.ArgumentMatchers.eq("autre.compte"));
        assertThat(contexte.getAllValues()).hasSize(4)
                .allSatisfy(transmis -> assertThat(transmis.identifiantUtilisateur()).isEqualTo("u7kq-3mpx-9w"));
    }
}
