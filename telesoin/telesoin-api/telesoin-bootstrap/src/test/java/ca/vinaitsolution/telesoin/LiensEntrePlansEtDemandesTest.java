package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.demande.DemandesPourLesPlans;
import ca.vinaitsolution.telesoin.application.plan.PlansPourLesDemandes;
import ca.vinaitsolution.telesoin.domain.demande.PlansIssusDesDemandes.PlanIssu;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.plan.DemandesDOrigine.DemandeDOrigine;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Les ports entre plans et demandes, implantés au démarrage sur la lecture de chaque module (ADR-0124). */
@DisplayName("Liens entre plans d'intervention et demandes de services")
class LiensEntrePlansEtDemandesTest {

    private static final ContexteAutorisation CONTEXTE = new ContexteAutorisation("inf.tremblay",
            IdentifiantEtablissement.capitaleNationale(), Set.of(), Set.of());
    private static final IdentifiantUsager USAGER = IdentifiantUsager.de(new UUID(1, 1).toString());
    private static final UUID DEMANDE = new UUID(2, 1);

    @Test
    @DisplayName("les demandes lues par leur module passent aux plans telles quelles, champ par champ")
    void demandes() {
        DemandesPourLesPlans lecture = mock(DemandesPourLesPlans.class);
        DemandesPourLesPlans.DemandeLisible lue = new DemandesPourLesPlans.DemandeLisible(DEMANDE, USAGER,
                "Soins infirmiers — Plaie", "Reçue", Instant.EPOCH);
        when(lecture.deLUsager(CONTEXTE, USAGER)).thenReturn(List.of(lue));
        when(lecture.lisible(CONTEXTE, DEMANDE)).thenReturn(Optional.of(lue));
        when(lecture.lisible(CONTEXTE, new UUID(9, 9))).thenReturn(Optional.empty());
        LiensEntrePlansEtDemandes.DemandesVuesParLesPlans port = new LiensEntrePlansEtDemandes.DemandesVuesParLesPlans(
                lecture);
        DemandeDOrigine attendue = new DemandeDOrigine(DEMANDE, USAGER, "Soins infirmiers — Plaie", "Reçue",
                Instant.EPOCH);

        assertThat(port.deLUsager(CONTEXTE, USAGER)).containsExactly(attendue);
        assertThat(port.lisible(CONTEXTE, DEMANDE)).contains(attendue);
        assertThat(port.lisible(CONTEXTE, new UUID(9, 9))).isEmpty();
    }

    @Test
    @DisplayName("les plans lus par leur module passent aux demandes par leur type et leur titre")
    void plans() {
        PlansPourLesDemandes lecture = mock(PlansPourLesDemandes.class);
        UUID plan = new UUID(3, 1);
        when(lecture.issusDe(CONTEXTE, USAGER, DEMANDE)).thenReturn(List.of(
                new PlansPourLesDemandes.PlanLisible(plan, USAGER, "PSI", "PSI de Louise")));

        assertThat(new LiensEntrePlansEtDemandes.PlansVusParLesDemandes(lecture).issusDe(CONTEXTE, USAGER, DEMANDE))
                .containsExactly(new PlanIssu(plan, USAGER, "PSI", "PSI de Louise"));
    }
}
