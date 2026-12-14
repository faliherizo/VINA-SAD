package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.identite.PreparerLesLiaisonsInstitutionnelles;
import ca.vinaitsolution.telesoin.application.identite.PreparerLesLiaisonsInstitutionnelles.Demande;
import ca.vinaitsolution.telesoin.application.identite.PreparerLesLiaisonsInstitutionnelles.VueLiaisonDuCompte;
import ca.vinaitsolution.telesoin.application.identite.PreparerLesLiaisonsInstitutionnelles.VueLiaisonPreparee;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

/** Les points d'entrée d'ADR-0261 relaient le contexte de la requête, et rien d'autre : les décisions sont ailleurs. */
@DisplayName("Points d'entrée de la liaison institutionnelle préparée (18.1, 18.12; ADR-0261)")
class LiaisonsPrepareesControllerTest {

    private static final ContexteAutorisation CONTEXTE = ContexteAutorisation.systeme(
            new IdentifiantEtablissement("SQ-AT"));
    private static final Instant LE = Instant.parse("2026-12-13T14:00:00Z");

    private final PreparerLesLiaisonsInstitutionnelles preparer = mock(PreparerLesLiaisonsInstitutionnelles.class);
    private final FournisseurContexte fournisseur = mock(FournisseurContexte.class);
    private final MockHttpServletRequest requete = new MockHttpServletRequest();
    private final LiaisonsPrepareesController controleur = new LiaisonsPrepareesController(preparer, fournisseur);

    @Test
    @DisplayName("lister, consulter, préparer et révoquer sous le contexte de la requête")
    void relais() {
        when(fournisseur.depuis(requete)).thenReturn(CONTEXTE);
        var vue = new VueLiaisonPreparee("inf.tremblay.at", "11111111-1111-4111-8111-111111111111", null,
                "adm.abitibi", LE, LE.plusSeconds(86_400));
        var etat = new VueLiaisonDuCompte("inf.tremblay.at", "https://idp", false, null, vue);
        when(preparer.enAttente(CONTEXTE)).thenReturn(List.of(vue));
        when(preparer.consulter(CONTEXTE, "inf.tremblay.at")).thenReturn(etat);
        when(preparer.preparer(CONTEXTE, "inf.tremblay.at", new Demande(vue.objet(), null))).thenReturn(vue);

        assertThat(controleur.enAttente(requete)).containsExactly(vue);
        assertThat(controleur.consulter(requete, "inf.tremblay.at")).isEqualTo(etat);
        assertThat(controleur.preparer(requete, "inf.tremblay.at",
                new LiaisonsPrepareesController.DemandeDePreparation(vue.objet(), null))).isEqualTo(vue);
        controleur.revoquer(requete, "inf.tremblay.at");

        verify(preparer).revoquer(CONTEXTE, "inf.tremblay.at");
    }
}
