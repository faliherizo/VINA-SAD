package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.suivi.ConfierLesSuivis;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Le point d'entrée du transfert d'un suivi entre équipes transmet le geste sous le contexte (FONC-P10, ADR-0119). */
@DisplayName("Point d'entrée du transfert d'un suivi entre équipes (FONC-P10)")
class TransfertDesSuivisControllerTest {

    @Test
    @DisplayName("transférer")
    void transferer() {
        ConfierLesSuivis confier = mock(ConfierLesSuivis.class);
        FournisseurContexte fournisseur = mock(FournisseurContexte.class);
        HttpServletRequest requete = mock(HttpServletRequest.class);
        ContexteAutorisation contexte = new ContexteAutorisation("pil", IdentifiantEtablissement.capitaleNationale(),
                Set.of(), Set.of());
        when(fournisseur.depuis(requete)).thenReturn(contexte);
        UUID usager = UUID.randomUUID();
        UUID equipe = UUID.randomUUID();

        new TransfertDesSuivisController(confier, fournisseur).transferer(requete, usager,
                new TransfertDesSuivisController.DemandeDeTransfert(equipe, "Déménagement"));

        verify(confier).transferer(contexte, new IdentifiantUsager(usager), new IdentifiantEquipe(equipe),
                "Déménagement");
    }
}
