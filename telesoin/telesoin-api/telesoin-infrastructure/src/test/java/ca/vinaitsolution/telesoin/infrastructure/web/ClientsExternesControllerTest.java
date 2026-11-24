package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.clientexterne.AdministrerLesClientsExternes;
import ca.vinaitsolution.telesoin.application.clientexterne.AdministrerLesClientsExternes.CommandeClient;
import ca.vinaitsolution.telesoin.application.clientexterne.AdministrerLesClientsExternes.VueClient;
import ca.vinaitsolution.telesoin.application.clientexterne.AdministrerLesClientsExternes.VueClientsExternes;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import ca.vinaitsolution.telesoin.infrastructure.securite.externe.ReglagesDeLApiExterne;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Point d'entrée de l'administration des clients externes (ADR-0096)")
class ClientsExternesControllerTest {

    @Test
    @DisplayName("consulter montre l'émetteur exigé; enregistrer et révoquer passent au cas d'utilisation")
    void gestes() {
        AdministrerLesClientsExternes administrer = mock(AdministrerLesClientsExternes.class);
        FournisseurContexte fournisseur = mock(FournisseurContexte.class);
        HttpServletRequest requete = mock(HttpServletRequest.class);
        ContexteAutorisation contexte = new ContexteAutorisation("admin", IdentifiantEtablissement.capitaleNationale(),
                Set.of(), Set.of());
        VueClient client = new VueClient("id", "alpha", "svc.alpha", List.of("telesoin.demandes.lire"), false, "admin",
                Instant.EPOCH, true, null, null, null);
        VueClientsExternes clients = new VueClientsExternes(List.of(client), List.of());
        when(fournisseur.depuis(requete)).thenReturn(contexte);
        when(administrer.lister(contexte)).thenReturn(clients);
        when(administrer.enregistrer(contexte, new CommandeClient("alpha", "svc.alpha",
                List.of("telesoin.demandes.lire"), true))).thenReturn(client);
        when(administrer.revoquer(contexte, "id", "fin")).thenReturn(client);
        ClientsExternesController controleur = new ClientsExternesController(administrer, fournisseur,
                new ReglagesDeLApiExterne("https://emetteur", null, "telesoin-api-externe", null, null));

        ClientsExternesController.VueAdministration vue = controleur.consulter(requete);

        assertThat(vue.clientsExternes()).isSameAs(clients);
        assertThat(vue.emetteur()).isEqualTo(new ClientsExternesController.VueEmetteur(true, "https://emetteur",
                "telesoin-api-externe"));
        assertThat(controleur.enregistrer(requete, new ClientsExternesController.DemandeClient("alpha", "svc.alpha",
                List.of("telesoin.demandes.lire"), true))).isSameAs(client);
        assertThat(controleur.revoquer(requete, "id", new ClientsExternesController.DemandeRevocation("fin")))
                .isSameAs(client);
    }
}
