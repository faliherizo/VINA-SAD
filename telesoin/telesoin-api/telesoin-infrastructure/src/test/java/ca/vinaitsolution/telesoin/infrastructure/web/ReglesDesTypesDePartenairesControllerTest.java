package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.partenaire.AdministrerLesReglesDesTypes;
import ca.vinaitsolution.telesoin.application.partenaire.AdministrerLesReglesDesTypes.CommandePlage;
import ca.vinaitsolution.telesoin.application.partenaire.AdministrerLesReglesDesTypes.CommandeRegles;
import ca.vinaitsolution.telesoin.application.partenaire.AdministrerLesReglesDesTypes.VueReglesDesTypes;
import ca.vinaitsolution.telesoin.application.partenaire.AdministrerLesReglesDesTypes.VueVersion;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Le point d'entrée des règles par type transmet la lecture, l'historique et la publication (ADR-0141). */
@DisplayName("Point d'entrée des règles par type de prestataire (critère 8.3, ADR-0141)")
class ReglesDesTypesDePartenairesControllerTest {

    private final AdministrerLesReglesDesTypes administrer = mock(AdministrerLesReglesDesTypes.class);
    private final FournisseurContexte fournisseur = mock(FournisseurContexte.class);
    private final HttpServletRequest requete = mock(HttpServletRequest.class);
    private final ContexteAutorisation contexte = new ContexteAutorisation("admin",
            IdentifiantEtablissement.capitaleNationale(), Set.of(), Set.of());
    private final ReglesDesTypesDePartenairesController controleur = new ReglesDesTypesDePartenairesController(
            administrer, fournisseur);

    @Test
    @DisplayName("la publication part avec chaque règle et ses plages; les lectures aussi")
    void publierEtLire() {
        UUID categorie = UUID.randomUUID();
        VueReglesDesTypes vue = mock(VueReglesDesTypes.class);
        List<VueVersion> versions = List.of();
        when(fournisseur.depuis(requete)).thenReturn(contexte);
        when(administrer.consulter(contexte)).thenReturn(vue);
        when(administrer.versions(contexte, "t-1")).thenReturn(versions);
        when(administrer.publier(contexte, "t-1", new CommandeRegles(List.of("MESSAGES"), List.of("ECHEANCE"),
                List.of(categorie), List.of(), 30, "APPLICATION_D_AUTHENTIFICATION", List.of(new CommandePlage(List.of("MONDAY"), "08:00",
                "17:00")), 2, false, "Entente"))).thenReturn(vue);
        when(administrer.publier(contexte, "t-2", new CommandeRegles(null, null, null, null, null, "APPLICATION_D_AUTHENTIFICATION", null, null,
                true, "Fermer"))).thenReturn(vue);

        assertThat(controleur.consulter(requete)).isSameAs(vue);
        assertThat(controleur.versions(requete, "t-1")).isSameAs(versions);
        assertThat(controleur.publier(requete, "t-1", new ReglesDesTypesDePartenairesController.DemandeRegles(
                List.of("MESSAGES"), List.of("ECHEANCE"), List.of(categorie), List.of(), 30,
                "APPLICATION_D_AUTHENTIFICATION",
                List.of(new ReglesDesTypesDePartenairesController.DemandePlage(List.of("MONDAY"), "08:00", "17:00")),
                2, false, "Entente"))).isSameAs(vue);
        assertThat(controleur.publier(requete, "t-2", new ReglesDesTypesDePartenairesController.DemandeRegles(
                null, null, null, null, null, "APPLICATION_D_AUTHENTIFICATION", null, null, true, "Fermer"))).isSameAs(vue);
    }
}
