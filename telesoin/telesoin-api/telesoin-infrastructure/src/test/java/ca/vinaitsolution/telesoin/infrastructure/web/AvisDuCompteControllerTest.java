package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.identite.ConsulterSesAvis;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;

/** US-647 — le compte des avis est celui de la session, jamais un paramètre de la requête. */
@DisplayName("Avis du compte de la session (US-647)")
class AvisDuCompteControllerTest {

    private final ConsulterSesAvis avis = mock(ConsulterSesAvis.class);
    private final FournisseurContexte contextes = mock(FournisseurContexte.class);
    private final AvisDuCompteController controleur = new AvisDuCompteController(avis, contextes);
    private final ContexteAutorisation contexte = new ContexteAutorisation("dossier-rita",
            IdentifiantEtablissement.capitaleNationale(), Set.of(), Set.of(Role.ROLE_TS_USAGER));
    private final MockHttpServletRequest requete = new MockHttpServletRequest();

    @Test
    @DisplayName("lit et marque lus les avis du compte de connexion de la session")
    void compteDeLaSession() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("telesoin.session.compte", "rita-verse");
        requete.setSession(session);
        requete.setParameter("compte", "autre-compte");
        when(contextes.depuis(requete)).thenReturn(contexte);
        List<ConsulterSesAvis.VueAvisAuCompte> vues = List.of(new ConsulterSesAvis.VueAvisAuCompte("a", "DOSSIER_REGROUPE", "t"));
        when(avis.nonLus(contexte, "rita-verse")).thenReturn(vues);
        UUID identifiant = UUID.randomUUID();

        assertThat(controleur.avisNonLus(requete)).isSameAs(vues);
        controleur.avisLu(requete, identifiant);

        verify(avis).prendreConnaissance(contexte, "rita-verse", identifiant);
    }

    @Test
    @DisplayName("sans session ouverte par une connexion, le compte est vide")
    void sansSession() {
        when(contextes.depuis(requete)).thenReturn(contexte);

        controleur.avisNonLus(requete);

        verify(avis).nonLus(contexte, "");
    }
}
