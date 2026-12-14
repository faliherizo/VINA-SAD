package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.identite.ConfigurerLaFederationCitoyenne;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

@DisplayName("Point d'entrée de l'identité numérique d'un établissement, côté exploitation (US-649)")
class FederationCitoyenneControllerTest {

    private static final ContexteAutorisation CONTEXTE = ContexteAutorisation.systeme(
            new IdentifiantEtablissement("SQ-CN"));

    @Test
    @DisplayName("consulter et enregistrer relaient le contexte de la requête et le réglage à l'identique")
    void consulterEtEnregistrer() {
        ConfigurerLaFederationCitoyenne configurer = mock(ConfigurerLaFederationCitoyenne.class);
        FournisseurContexte fournisseur = mock(FournisseurContexte.class);
        MockHttpServletRequest requete = new MockHttpServletRequest();
        when(fournisseur.depuis(requete)).thenReturn(CONTEXTE);
        var vue = new ConfigurerLaFederationCitoyenne.VueFederationCitoyenne("SQ-CN", false, null, null, null, null,
                false, List.of(), null, List.of(), null, false, null, null);
        var reglage = new ConfigurerLaFederationCitoyenne.Reglage("SQIN simulé", "https://idp/realms/citoyen",
                "telesoin", "env:SECRET", List.of(), null, List.of("n1", "n2"), "n2", true);
        when(configurer.consulter(CONTEXTE, "SQ-CN")).thenReturn(vue);
        when(configurer.enregistrer(CONTEXTE, "SQ-CN", reglage)).thenReturn(vue);
        FederationCitoyenneController controleur = new FederationCitoyenneController(configurer, fournisseur);

        assertThat(controleur.consulter(requete, "SQ-CN")).isEqualTo(vue);
        assertThat(controleur.enregistrer(requete, "SQ-CN", new FederationCitoyenneController
                .DemandeFederationCitoyenne("SQIN simulé", "https://idp/realms/citoyen", "telesoin", "env:SECRET",
                List.of(), null, List.of("n1", "n2"), "n2", true))).isEqualTo(vue);
    }
}
