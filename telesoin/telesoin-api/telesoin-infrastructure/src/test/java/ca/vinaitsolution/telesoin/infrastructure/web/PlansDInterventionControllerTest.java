package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.plan.CiblerLesTypesDePlan;
import ca.vinaitsolution.telesoin.application.plan.ConsulterLesPlansDIntervention;
import ca.vinaitsolution.telesoin.application.plan.RedigerLesPlansDIntervention;
import ca.vinaitsolution.telesoin.application.plan.SaisieDesPlans;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/**
 * Le contenu d'une version, à la frontière (ADR-0142) : au moins un élément ou une inscription, et chaque inscription
 * transmise telle que saisie — la numérotation et la vérification reviennent au serveur.
 */
@DisplayName("Point d'entrée des plans — inscriptions en registre (critère 4.2, ADR-0142)")
class PlansDInterventionControllerTest {

    private static final LocalDate JOUR = LocalDate.of(2027, 3, 1);

    @Test
    @DisplayName("un contenu porte au moins un élément ou une inscription")
    void contenuNonVide() {
        PlansDInterventionController.DemandeDInscription constat = new PlansDInterventionController.DemandeDInscription(
                null, "constats", JOUR, "JT", Map.of("probleme", "Plaie"), null, null);
        assertThat(new PlansDInterventionController.DemandeDeContenu(JOUR, null, List.of(), null).isNonVide())
                .isFalse();
        assertThat(new PlansDInterventionController.DemandeDeContenu(JOUR, null, List.of(), List.of()).isNonVide())
                .isFalse();
        assertThat(new PlansDInterventionController.DemandeDeContenu(JOUR, null, List.of(), List.of(constat))
                .isNonVide()).isTrue();
    }

    @Test
    @DisplayName("les inscriptions saisies passent à la rédaction telles quelles; sans inscription, aucune")
    void inscriptionsTransmises() {
        RedigerLesPlansDIntervention rediger = mock(RedigerLesPlansDIntervention.class);
        FournisseurContexte fournisseur = mock(FournisseurContexte.class);
        HttpServletRequest requete = mock(HttpServletRequest.class);
        ContexteAutorisation contexte = new ContexteAutorisation("inf", IdentifiantEtablissement.capitaleNationale(),
                Set.of(), Set.of());
        when(fournisseur.depuis(requete)).thenReturn(contexte);
        when(rediger.reviser(eq(contexte), any(), any(), any())).thenReturn(2);
        PlansDInterventionController controleur = new PlansDInterventionController(
                mock(ConsulterLesPlansDIntervention.class), rediger, mock(CiblerLesTypesDePlan.class), fournisseur);
        UUID usager = UUID.randomUUID();
        UUID plan = UUID.randomUUID();
        UUID cle = UUID.randomUUID();

        assertThat(controleur.reviser(requete, usager, plan, new PlansDInterventionController.DemandeDeRevision(1,
                new PlansDInterventionController.DemandeDeContenu(JOUR, "Réévaluation", List.of(), List.of(
                        new PlansDInterventionController.DemandeDInscription(cle, "constats", JOUR, "JT",
                                Map.of("probleme", "Plaie"), JOUR, "JT"))))).numero()).isEqualTo(2);
        controleur.reviser(requete, usager, plan, new PlansDInterventionController.DemandeDeRevision(2,
                new PlansDInterventionController.DemandeDeContenu(JOUR, "Rien", List.of(), null)));

        ArgumentCaptor<RedigerLesPlansDIntervention.Revision> revisions =
                ArgumentCaptor.forClass(RedigerLesPlansDIntervention.Revision.class);
        verify(rediger, org.mockito.Mockito.times(2)).reviser(eq(contexte), eq(new IdentifiantUsager(usager)),
                eq(plan), revisions.capture());
        assertThat(revisions.getAllValues().getFirst().contenu().inscriptions()).containsExactly(
                new SaisieDesPlans.SaisieDInscription(cle, "constats", JOUR, "JT", Map.of("probleme", "Plaie"), JOUR,
                        "JT"));
        assertThat(revisions.getAllValues().get(1).contenu().inscriptions()).isEmpty();
    }
}
