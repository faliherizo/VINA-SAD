package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.facturation.GererLesFormatsDeFacture;
import ca.vinaitsolution.telesoin.application.facturation.GererLesFormatsDeFacture.VueEssai;
import ca.vinaitsolution.telesoin.application.facturation.GererLesFormatsDeFacture.VueFormats;
import ca.vinaitsolution.telesoin.application.facturation.GererLesFormatsDeFacture.VueVersion;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Le point d'entrée des formats de facture transmet chaque geste, sous le contexte de la requête (ADR-0110). */
@DisplayName("Point d'entrée des formats de facture (critère 9.1, ADR-0110)")
class FormatsDeFactureControllerTest {

    @Test
    @DisplayName("lister, décrire, essayer, mettre en vigueur, rétablir")
    void gestes() {
        GererLesFormatsDeFacture gerer = mock(GererLesFormatsDeFacture.class);
        FournisseurContexte fournisseur = mock(FournisseurContexte.class);
        HttpServletRequest requete = mock(HttpServletRequest.class);
        ContexteAutorisation contexte = new ContexteAutorisation("pil", IdentifiantEtablissement.capitaleNationale(),
                Set.of(), Set.of());
        UUID id = UUID.randomUUID();
        VueFormats formats = new VueFormats(null, List.of(), List.of());
        VueVersion version = new VueVersion(id.toString(), null, 1, "n", null, "pil", Instant.EPOCH, false, false);
        VueEssai essai = new VueEssai(true, 1, 1, List.of(), List.of(), List.of());
        GererLesFormatsDeFacture.CommandeFormat commande = new GererLesFormatsDeFacture.CommandeFormat(null, "n", null);
        GererLesFormatsDeFacture.CommandeEssai lecture = new GererLesFormatsDeFacture.CommandeEssai(id, new byte[0]);
        when(fournisseur.depuis(requete)).thenReturn(contexte);
        when(gerer.formats(contexte)).thenReturn(formats);
        when(gerer.enregistrer(contexte, commande)).thenReturn(version);
        when(gerer.essayer(contexte, id, lecture)).thenReturn(essai);
        when(gerer.activer(contexte, id, "m")).thenReturn(formats);
        when(gerer.retablir(contexte, id, "r")).thenReturn(formats);
        FormatsDeFactureController controleur = new FormatsDeFactureController(gerer, fournisseur);

        assertThat(controleur.formats(requete)).isSameAs(formats);
        assertThat(controleur.enregistrer(requete, commande)).isSameAs(version);
        assertThat(controleur.essayer(requete, id, lecture)).isSameAs(essai);
        assertThat(controleur.activer(requete, id, new FormatsDeFactureController.DemandeDActivation("m")))
                .isSameAs(formats);
        assertThat(controleur.retablir(requete, new FormatsDeFactureController.DemandeDeRetour(id, "r")))
                .isSameAs(formats);
    }
}
