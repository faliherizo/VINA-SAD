package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.sante.ConsignerUnSuiviDeLaMedication;
import ca.vinaitsolution.telesoin.application.sante.ConsignerUneAdministration;
import ca.vinaitsolution.telesoin.application.sante.ConsulterLeSuiviDeLaMedication;
import ca.vinaitsolution.telesoin.application.sante.VueDuSuiviDeLaMedication;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.sante.IssueDAdministration;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Le point d'entrée de la médication en SAD transmet lecture et consignations, pour l'usager du chemin (ADR-0176). */
@DisplayName("Point d'entrée de la médication en SAD (addenda 1, Q40; ADR-0176)")
class SuiviDeLaMedicationControllerTest {

    private final ConsulterLeSuiviDeLaMedication consultation = mock(ConsulterLeSuiviDeLaMedication.class);
    private final ConsignerUneAdministration administration = mock(ConsignerUneAdministration.class);
    private final ConsignerUnSuiviDeLaMedication suivi = mock(ConsignerUnSuiviDeLaMedication.class);
    private final FournisseurContexte fournisseur = mock(FournisseurContexte.class);
    private final HttpServletRequest requete = mock(HttpServletRequest.class);
    private final ContexteAutorisation contexte = new ContexteAutorisation("inf.tremblay",
            IdentifiantEtablissement.capitaleNationale(), Set.of(), Set.of());
    private final SuiviDeLaMedicationController controleur = new SuiviDeLaMedicationController(consultation,
            administration, suivi, fournisseur);

    @Test
    @DisplayName("lire, administrer et suivre, pour l'usager nommé au chemin")
    void gestes() {
        UUID usager = UUID.randomUUID();
        IdentifiantUsager identifiant = new IdentifiantUsager(usager);
        VueDuSuiviDeLaMedication vue = new VueDuSuiviDeLaMedication(usager.toString(), List.of(), List.of(), List.of(),
                List.of(), List.of());
        ConsignerUneAdministration.CommandeAdministration administrer =
                new ConsignerUneAdministration.CommandeAdministration(UUID.randomUUID(), IssueDAdministration.DONNEE,
                        null, Instant.parse("2026-12-01T13:00:00Z"), "1 comprimé", null, null, null, null);
        ConsignerUnSuiviDeLaMedication.CommandeSuivi suivre = new ConsignerUnSuiviDeLaMedication.CommandeSuivi(null,
                Instant.parse("2026-12-01T13:00:00Z"), UUID.randomUUID(), null, null, null, null, null, null);
        when(fournisseur.depuis(requete)).thenReturn(contexte);
        when(consultation.lire(contexte, identifiant)).thenReturn(vue);
        when(administration.consigner(contexte, identifiant, administrer)).thenReturn(vue);
        when(suivi.consigner(contexte, identifiant, suivre)).thenReturn(vue);

        assertThat(controleur.consulter(requete, usager)).isSameAs(vue);
        assertThat(controleur.administrer(requete, usager, administrer)).isSameAs(vue);
        assertThat(controleur.observer(requete, usager, suivre)).isSameAs(vue);
    }
}
