package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.tournee.ReconcilierLesSaisies;
import ca.vinaitsolution.telesoin.application.tournee.VuesDeLaReconciliation.VueReconciliation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.tournee.EtatChangeDepuisLaLecture;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.ProblemDetail;

/** Le point d'entrée de la réconciliation transmet chaque geste, et dit 409 quand le service a changé (ADR-0084). */
@DisplayName("Point d'entrée de la réconciliation des saisies de terrain (critère 6.9, ADR-0084)")
class ReconciliationsControllerTest {

    @Test
    @DisplayName("lire, appliquer sous la version lue, écarter motivé; un état changé est un conflit")
    void gestes() {
        ReconcilierLesSaisies reconcilier = mock(ReconcilierLesSaisies.class);
        FournisseurContexte fournisseur = mock(FournisseurContexte.class);
        HttpServletRequest requete = mock(HttpServletRequest.class);
        ContexteAutorisation contexte = new ContexteAutorisation("pil", IdentifiantEtablissement.capitaleNationale(),
                Set.of(), Set.of());
        VueReconciliation vue = new VueReconciliation("t-1", "o-1", "u-1", "inf", "NOTE_D_INTERVENTION",
                "Note d'intervention", null, null, null, List.of(), List.of(), 0, 0, true, null, null);
        when(fournisseur.depuis(requete)).thenReturn(contexte);
        when(reconcilier.consulter(contexte, "t-1")).thenReturn(vue);
        when(reconcilier.appliquer(contexte, "t-1", 2)).thenReturn(vue);
        when(reconcilier.ecarter(contexte, "t-1", "Doublon")).thenReturn(vue);
        ReconciliationsController controleur = new ReconciliationsController(reconcilier, fournisseur);

        assertThat(controleur.consulter(requete, "t-1")).isSameAs(vue);
        assertThat(controleur.appliquer(requete, "t-1", new ReconciliationsController.DemandeApplication(2)))
                .isSameAs(vue);
        assertThat(controleur.ecarter(requete, "t-1", new ReconciliationsController.DemandeEcart("Doublon")))
                .isSameAs(vue);
        ProblemDetail probleme = controleur.etatChange(new EtatChangeDepuisLaLecture("version 1 lue, 2 maintenant"));
        assertThat(probleme.getStatus()).isEqualTo(409);
        assertThat(probleme.getDetail()).contains("version 1 lue");
        assertThat(probleme.getTitle()).isEqualTo("Service changé depuis votre lecture");
    }
}
