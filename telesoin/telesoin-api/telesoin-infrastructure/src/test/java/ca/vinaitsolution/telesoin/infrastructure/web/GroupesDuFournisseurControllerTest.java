package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.identite.ConfigurerLaFederation;
import ca.vinaitsolution.telesoin.application.identite.DeciderDesRolesProposes;
import ca.vinaitsolution.telesoin.application.identite.GererLesAccesLocaux;
import ca.vinaitsolution.telesoin.application.identite.GererLesCorrespondancesDeGroupes;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

/** Les points d'entrée d'ADR-0249 relaient le contexte de la requête, et rien d'autre : les décisions sont ailleurs. */
@DisplayName("Points d'entrée des groupes du fournisseur et de l'essai de connexion (18.8, 18.12; ADR-0249)")
class GroupesDuFournisseurControllerTest {

    private static final ContexteAutorisation CONTEXTE = ContexteAutorisation.systeme(
            new IdentifiantEtablissement("SQ-CN"));
    private static final Instant LE = Instant.parse("2026-11-18T14:00:00Z");

    private final GererLesCorrespondancesDeGroupes correspondances = mock(GererLesCorrespondancesDeGroupes.class);
    private final DeciderDesRolesProposes propositions = mock(DeciderDesRolesProposes.class);
    private final FournisseurContexte fournisseur = mock(FournisseurContexte.class);
    private final MockHttpServletRequest requete = new MockHttpServletRequest();
    private final GroupesDuFournisseurController controleur = new GroupesDuFournisseurController(correspondances,
            propositions, fournisseur);

    @Test
    @DisplayName("correspondances : lister, déclarer, retirer sous le contexte de la requête")
    void correspondances() {
        when(fournisseur.depuis(requete)).thenReturn(CONTEXTE);
        var vue = new GererLesCorrespondancesDeGroupes.VueCorrespondance("id", "grp", "Infirmières", "role",
                "Infirmière", "adm.roy", LE);
        var declaration = new GererLesCorrespondancesDeGroupes.Declaration("grp", "Infirmières", UUID.randomUUID());
        when(correspondances.lister(CONTEXTE)).thenReturn(List.of(vue));
        when(correspondances.declarer(CONTEXTE, declaration)).thenReturn(vue);
        UUID id = UUID.randomUUID();

        assertThat(controleur.correspondances(requete)).containsExactly(vue);
        assertThat(controleur.declarer(requete, declaration)).isEqualTo(vue);
        controleur.retirer(requete, id);

        verify(correspondances).retirer(CONTEXTE, id);
    }

    @Test
    @DisplayName("propositions : lister, confirmer, refuser sous le contexte de la requête")
    void propositions() {
        when(fournisseur.depuis(requete)).thenReturn(CONTEXTE);
        var vue = new DeciderDesRolesProposes.VueProposition("id", "inf.tremblay", "role", "Infirmière", "grp", LE);
        when(propositions.enAttente(CONTEXTE)).thenReturn(List.of(vue));
        UUID confirmee = UUID.randomUUID();
        UUID refusee = UUID.randomUUID();

        assertThat(controleur.propositions(requete)).containsExactly(vue);
        controleur.confirmer(requete, confirmee);
        controleur.refuser(requete, refusee);

        verify(propositions).confirmer(CONTEXTE, confirmee);
        verify(propositions).refuser(CONTEXTE, refusee);
    }

    @Test
    @DisplayName("essai de connexion du fournisseur et réglage Entra ID transmis à l'identique")
    void essaiEtReglage() {
        ConfigurerLaFederation configurer = mock(ConfigurerLaFederation.class);
        IdentitesDesEtablissementsController identites = new IdentitesDesEtablissementsController(configurer,
                mock(GererLesAccesLocaux.class), fournisseur);
        when(fournisseur.depuis(requete)).thenReturn(CONTEXTE);
        var essai = new ConfigurerLaFederation.VueEssai("SQ-CN", true,
                List.of(new ConfigurerLaFederation.VueVerification("DECOUVERTE", true, "https://idp")));
        when(configurer.essayer(CONTEXTE, "SQ-CN")).thenReturn(essai);

        assertThat(identites.essayerLaFederation(requete, "SQ-CN")).isEqualTo(essai);

        var demande = new IdentitesDesEtablissementsController.DemandeFederation("Entra ID",
                "https://login.microsoftonline.com/9b2f4c1e-0d3a-4e5b-8c7d-6f1a2b3c4d5e/v2.0", "client",
                "env:OIDC_SQ_CN_CERTIFICAT", "preferred_username", List.of(), "Approbation", false, true,
                "CERTIFICAT", "9b2f4c1e-0d3a-4e5b-8c7d-6f1a2b3c4d5e", true);
        identites.configurerLaFederation(requete, "SQ-CN", demande);
        verify(configurer).enregistrer(CONTEXTE, "SQ-CN", new ConfigurerLaFederation.Reglage("Entra ID",
                demande.emetteur(), "client", "env:OIDC_SQ_CN_CERTIFICAT", "preferred_username", List.of(),
                "Approbation", false, true, "CERTIFICAT", "9b2f4c1e-0d3a-4e5b-8c7d-6f1a2b3c4d5e", true));
    }
}
