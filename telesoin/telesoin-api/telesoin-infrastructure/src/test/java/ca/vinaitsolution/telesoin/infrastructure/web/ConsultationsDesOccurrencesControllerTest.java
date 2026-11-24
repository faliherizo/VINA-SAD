package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.servicerendu.RelierLesConsultations;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Le point d'entrée des consultations d'une occurrence transmet la lecture et la liaison telles quelles (ADR-0076). */
@DisplayName("Point d'entrée des consultations d'une occurrence (critère 5.8, ADR-0076)")
class ConsultationsDesOccurrencesControllerTest {

    @Test
    @DisplayName("la lecture et la liaison partent avec l'occurrence et la consultation")
    void lireEtRelier() {
        RelierLesConsultations relier = mock(RelierLesConsultations.class);
        FournisseurContexte fournisseur = mock(FournisseurContexte.class);
        HttpServletRequest requete = mock(HttpServletRequest.class);
        ContexteAutorisation contexte = new ContexteAutorisation("inf.a", IdentifiantEtablissement.capitaleNationale(),
                Set.of(), Set.of());
        UUID consultation = UUID.randomUUID();
        RelierLesConsultations.VueConsultationsDeLOccurrence vue = mock(RelierLesConsultations.VueConsultationsDeLOccurrence.class);
        RelierLesConsultations.VueConsultationsDeLOccurrence apres = mock(RelierLesConsultations.VueConsultationsDeLOccurrence.class);
        when(fournisseur.depuis(requete)).thenReturn(contexte);
        when(relier.consultations(contexte, "o-1")).thenReturn(vue);
        when(relier.relier(contexte, "o-1", consultation)).thenReturn(apres);
        ConsultationsDesOccurrencesController controleur = new ConsultationsDesOccurrencesController(relier, fournisseur);

        assertThat(controleur.consultations(requete, "o-1")).isSameAs(vue);
        assertThat(controleur.relier(requete, "o-1", new ConsultationsDesOccurrencesController.DemandeLiaison(consultation)))
                .isSameAs(apres);
    }
}
