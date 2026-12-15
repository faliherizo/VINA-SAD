package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.identite.OuvrirUneSession;
import ca.vinaitsolution.telesoin.application.identite.SeConnecterParFederation;
import ca.vinaitsolution.telesoin.application.identite.FreinDesTentatives;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.AccesVhpRefuse;
import ca.vinaitsolution.telesoin.infrastructure.securite.EtablirLaSessionHttp;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

@DisplayName("Retour du fournisseur institutionnel quand VHP n'ouvre pas le module (US-639)")
class FederationControllerModuleVhpTest {

    @Test
    @DisplayName("la personne revient à la page de connexion avec une issue qui dit quoi faire")
    void moduleFerme() {
        SeConnecterParFederation seConnecter = mock(SeConnecterParFederation.class);
        EtablirLaSessionHttp etablir = mock(EtablirLaSessionHttp.class);
        when(seConnecter.achever("code", "etat", null)).thenReturn(new SeConnecterParFederation.Achevement(
                new OuvrirUneSession.PremiereEtape(null, false, "inf.tremblay"), "SQ-CN", Instant.EPOCH, false));
        FederationController controleur = new FederationController(seConnecter, etablir,
                mock(FreinDesTentatives.class), "/connexion");

        for (AccesVhpRefuse ferme : new AccesVhpRefuse[] {AccesVhpRefuse.inactif(), AccesVhpRefuse.inverifiable()}) {
            doThrow(ferme).when(etablir).deposer(any(), any(), any());

            assertThat(controleur.revenir(new MockHttpServletRequest(), new MockHttpServletResponse(), "code", "etat")
                    .getHeaders().getLocation()).hasToString("/connexion?federation=" + ferme.issue());
        }
    }
}
