package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.partenaire.ServicesDeclaresParLesPartenaires;
import ca.vinaitsolution.telesoin.application.partenaire.ServicesDeclaresParLesPartenaires.VueServiceDeclare;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Le point d'entrée des services déclarés par les partenaires transmet chaque geste (critère 8.5, ADR-0081). */
@DisplayName("Point d'entrée des services déclarés par les partenaires (critère 8.5, ADR-0081)")
class ServicesDeclaresControllerTest {

    @Test
    @DisplayName("déclarer et lire au portail; lire et décider sur le mandat")
    void gestes() {
        ServicesDeclaresParLesPartenaires services = mock(ServicesDeclaresParLesPartenaires.class);
        FournisseurContexte fournisseur = mock(FournisseurContexte.class);
        HttpServletRequest requete = mock(HttpServletRequest.class);
        ContexteAutorisation contexte = new ContexteAutorisation("julie", IdentifiantEtablissement.capitaleNationale(),
                Set.of(), Set.of());
        LocalDate lundi = LocalDate.of(2026, 11, 23);
        List<VueServiceDeclare> vue = List.of();
        when(fournisseur.depuis(requete)).thenReturn(contexte);
        when(services.mesServices(contexte)).thenReturn(vue);
        when(services.declarer(contexte, "m-1", new ServicesDeclaresParLesPartenaires.CommandeService(lundi, 45,
                "Aide au bain"))).thenReturn(vue);
        when(services.duMandat(contexte, "m-1")).thenReturn(vue);
        when(services.decider(contexte, "m-1", "s-1", new ServicesDeclaresParLesPartenaires.CommandeDecision(false,
                "Aucune visite"))).thenReturn(vue);
        ServicesDeclaresController controleur = new ServicesDeclaresController(services, fournisseur);

        assertThat(controleur.mesServices(requete)).isSameAs(vue);
        assertThat(controleur.declarer(requete, "m-1", new ServicesDeclaresController.DemandeService(lundi, 45,
                "Aide au bain"))).isSameAs(vue);
        assertThat(controleur.duMandat(requete, "m-1")).isSameAs(vue);
        assertThat(controleur.decider(requete, "m-1", "s-1", new ServicesDeclaresController.DemandeDecision(false,
                "Aucune visite"))).isSameAs(vue);
    }
}
