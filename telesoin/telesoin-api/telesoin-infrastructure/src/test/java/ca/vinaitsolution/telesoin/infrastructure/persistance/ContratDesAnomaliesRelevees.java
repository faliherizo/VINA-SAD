package ca.vinaitsolution.telesoin.infrastructure.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.planification.AnomalieRelevee;
import ca.vinaitsolution.telesoin.domain.planification.DepotAnomaliesRelevees;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Contrat du port des anomalies relevées par la veille (critère 6.7, ADR-0117). */
public abstract class ContratDesAnomaliesRelevees {

    private static final Instant HIER = Instant.parse("2026-11-24T14:00:00Z");
    private static final Instant DEMAIN = Instant.parse("2026-11-26T14:00:00Z");

    protected abstract DepotAnomaliesRelevees depot();

    protected abstract ContexteAutorisation contexte();

    /** Une équipe nouvelle de l'établissement du contexte. */
    protected abstract IdentifiantEquipe equipe();

    @Test
    @DisplayName("retient par équipe et par empreinte, remplace, oublie ce qui a commencé")
    void contrat() {
        ContexteAutorisation contexte = contexte();
        IdentifiantEquipe equipe = equipe();
        IdentifiantEquipe autre = equipe();
        AnomalieRelevee demain = AnomalieRelevee.apparue("demain", DEMAIN);
        depot().retenir(contexte, equipe, List.of(demain, AnomalieRelevee.apparue("hier", HIER)));
        depot().retenir(contexte, autre, List.of());

        assertThat(depot().deLEquipe(contexte, equipe)).containsExactlyInAnyOrder(demain,
                AnomalieRelevee.apparue("hier", HIER));
        assertThat(depot().deLEquipe(contexte, autre)).isEmpty();

        AnomalieRelevee revenue = demain.resolue(HIER).relevee(DEMAIN);
        depot().retenir(contexte, equipe, List.of(revenue));
        depot().oublierJusquA(contexte, equipe, HIER);

        assertThat(depot().deLEquipe(contexte, equipe)).containsExactly(revenue);
        depot().retenir(contexte, equipe, List.of(revenue.resolue(HIER)));
        assertThat(depot().deLEquipe(contexte, equipe)).containsExactly(revenue.resolue(HIER));
    }
}
