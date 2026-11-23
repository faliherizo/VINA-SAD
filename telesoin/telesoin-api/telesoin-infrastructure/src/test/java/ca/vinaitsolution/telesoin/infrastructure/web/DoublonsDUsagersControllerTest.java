package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.usager.GererLesDoublonsDUsagers;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Le point d'entrée des doublons transmet chaque geste, motif compris, au cas d'utilisation (ADR-0065). */
@DisplayName("Point d'entrée des doublons d'usagers (ADR-0065)")
class DoublonsDUsagersControllerTest {

    @Test
    @DisplayName("lister, fusionner, écarter et annuler passent tels quels au cas d'utilisation")
    void gestes() {
        GererLesDoublonsDUsagers gerer = mock(GererLesDoublonsDUsagers.class);
        FournisseurContexte fournisseur = mock(FournisseurContexte.class);
        HttpServletRequest requete = mock(HttpServletRequest.class);
        ContexteAutorisation contexte = new ContexteAutorisation("commis", IdentifiantEtablissement.capitaleNationale(),
                Set.of(), Set.of());
        when(fournisseur.depuis(requete)).thenReturn(contexte);
        UUID doublon = UUID.randomUUID();
        GererLesDoublonsDUsagers.VueDoublon vue = mock(GererLesDoublonsDUsagers.VueDoublon.class);
        when(gerer.doublons(contexte, false)).thenReturn(List.of(vue));
        when(gerer.fusionner(contexte, doublon, "Même personne")).thenReturn(vue);
        when(gerer.ecarter(contexte, doublon, "Jumeaux")).thenReturn(vue);
        when(gerer.annuler(contexte, doublon, "Erreur")).thenReturn(vue);
        DoublonsDUsagersController controleur = new DoublonsDUsagersController(gerer, fournisseur);
        assertThat(controleur.doublons(requete, false)).containsExactly(vue);
        assertThat(controleur.fusionner(requete, doublon,
                new DoublonsDUsagersController.DemandeDecision("Même personne"))).isSameAs(vue);
        assertThat(controleur.ecarter(requete, doublon, new DoublonsDUsagersController.DemandeDecision("Jumeaux")))
                .isSameAs(vue);
        assertThat(controleur.annuler(requete, doublon, new DoublonsDUsagersController.DemandeDecision("Erreur")))
                .isSameAs(vue);
    }
}
