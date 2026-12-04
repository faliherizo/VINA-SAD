package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.planification.AppliquerLePlanDeRoutes;
import ca.vinaitsolution.telesoin.application.planification.AssignationRefusee;
import ca.vinaitsolution.telesoin.application.planification.PlanifierLesRoutes;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Le point d'entrée des routes transmet l'optimisation et le verrou tels quels au cas d'utilisation (ADR-0062). */
@DisplayName("Point d'entrée des routes — optimisation et verrou (ADR-0062)")
class RoutesControllerTest {

    private final PlanifierLesRoutes routes = mock(PlanifierLesRoutes.class);
    private final AppliquerLePlanDeRoutes application = mock(AppliquerLePlanDeRoutes.class);
    private final FournisseurContexte fournisseur = mock(FournisseurContexte.class);
    private final RoutesController controleur = new RoutesController(routes, application, fournisseur);
    private final HttpServletRequest requete = mock(HttpServletRequest.class);
    private final ContexteAutorisation contexte = new ContexteAutorisation("pilote",
            IdentifiantEtablissement.capitaleNationale(), Set.of(), Set.of());

    @Test
    @DisplayName("une optimisation avec motif part comme réaffectation; un verrou nomme l'intervenant")
    void optimiserEtVerrouiller() {
        UUID equipe = UUID.randomUUID();
        UUID occurrence = UUID.randomUUID();
        LocalDate jour = LocalDate.of(2026, 11, 24);
        PlanifierLesRoutes.VuePlan plan = mock(PlanifierLesRoutes.VuePlan.class);
        when(fournisseur.depuis(requete)).thenReturn(contexte);
        when(routes.optimiser(contexte, equipe, jour, "Absence")).thenReturn(plan);
        assertThat(controleur.optimiser(requete, equipe, new RoutesController.DemandeOptimisation(jour, "Absence")))
                .isSameAs(plan);
        controleur.verrouiller(requete, equipe, new RoutesController.DemandeVerrou(occurrence, "inf.a"));
        verify(routes).verrouiller(contexte, equipe, occurrence, "inf.a");
    }

    @Test
    @DisplayName("une modification à la main part avec son intervenant, son ordre et son motif (critère 6.2)")
    void modifier() {
        UUID equipe = UUID.randomUUID();
        UUID visite = UUID.randomUUID();
        LocalDate jour = LocalDate.of(2026, 11, 24);
        PlanifierLesRoutes.VuePlan plan = mock(PlanifierLesRoutes.VuePlan.class);
        when(fournisseur.depuis(requete)).thenReturn(contexte);
        when(routes.modifier(contexte, equipe, jour, "inf.b", java.util.List.of(visite), "Urgence")).thenReturn(plan);
        assertThat(controleur.modifier(requete, equipe, new RoutesController.DemandeModification(jour, "inf.b",
                java.util.List.of(visite), "Urgence"))).isSameAs(plan);
    }

    @Test
    @DisplayName("un plan du jour se lit (200); sans plan, rien (204)")
    void plan() {
        UUID equipe = UUID.randomUUID();
        LocalDate jour = LocalDate.of(2026, 11, 24);
        PlanifierLesRoutes.VuePlan plan = mock(PlanifierLesRoutes.VuePlan.class);
        when(fournisseur.depuis(requete)).thenReturn(contexte);
        when(routes.plan(contexte, equipe, jour)).thenReturn(java.util.Optional.of(plan));
        assertThat(controleur.plan(requete, equipe, jour).getBody()).isSameAs(plan);
        when(routes.plan(contexte, equipe, jour)).thenReturn(java.util.Optional.empty());
        assertThat(controleur.plan(requete, equipe, jour).getStatusCode().value()).isEqualTo(204);
    }

    @Test
    @DisplayName("l'application du plan part avec son jour, son motif, sa précision et son acceptation (critère 6.5)")
    void appliquer() {
        UUID equipe = UUID.randomUUID();
        UUID motif = UUID.randomUUID();
        LocalDate jour = LocalDate.of(2026, 11, 24);
        AppliquerLePlanDeRoutes.VueApplication vue = mock(AppliquerLePlanDeRoutes.VueApplication.class);
        when(fournisseur.depuis(requete)).thenReturn(contexte);
        when(application.appliquer(contexte, equipe, new AppliquerLePlanDeRoutes.CommandeApplication(jour, motif,
                "Grippe", "Validé", true))).thenReturn(vue);
        assertThat(controleur.appliquer(requete, equipe, new RoutesController.DemandeApplication(jour, motif, "Grippe",
                "Validé", true))).isSameAs(vue);
    }

    @Test
    @DisplayName("un refus d'assignation : 409 s'il attend un motif, 422 s'il est bloqué, conflits joints")
    void refus() {
        AssignationRefusee enAttente = mock(AssignationRefusee.class);
        AssignationRefusee bloquee = mock(AssignationRefusee.class);
        when(enAttente.conflits()).thenReturn(java.util.List.of());
        when(bloquee.conflits()).thenReturn(java.util.List.of());
        when(bloquee.estBloquee()).thenReturn(true);
        var attente = controleur.enConflit(enAttente);
        var bloque = controleur.enConflit(bloquee);
        assertThat(attente.getStatusCode().value()).isEqualTo(409);
        assertThat(bloque.getStatusCode().value()).isEqualTo(422);
        assertThat(bloque.getBody().getProperties()).containsKey("conflits");
    }
}
