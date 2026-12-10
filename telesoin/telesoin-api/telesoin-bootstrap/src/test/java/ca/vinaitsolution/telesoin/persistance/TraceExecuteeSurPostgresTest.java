package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.route.DepotTracesExecutees;
import ca.vinaitsolution.telesoin.domain.route.PositionDeTrace;
import ca.vinaitsolution.telesoin.domain.route.TraceExecutee;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Tracé de la route exécutée sur PostgreSQL (critère 6.6; ADR-0207, Liquibase 247) : relu dans l'ordre des relevés,
 * un renvoi ne double rien, les jours passés s'oublient, et un autre établissement n'y voit rien.
 */
@DisplayName("Tracé de la route exécutée sur PostgreSQL (critère 6.6; Liquibase 247)")
class TraceExecuteeSurPostgresTest extends SurPostgresReel {

    private static final LocalDate MARDI = LocalDate.of(2026, 11, 24);
    private static final Instant NEUF_HEURES = Instant.parse("2026-11-24T14:00:00Z");

    @Autowired private DepotTracesExecutees traces;

    private static PositionDeTrace position(int minutes, double latitude) {
        return new PositionDeTrace(NEUF_HEURES.plusSeconds(minutes * 60L),
                TraceExecutee.surLaGrille(latitude, -68.523, 50));
    }

    @Test
    @DisplayName("relu dans l'ordre; renvoyé sans effet; oublié avant le premier jour conservé; cloisonné")
    void trace() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        ContexteAutorisation inf = new ContexteAutorisation("inf.a", ici, Set.of(), Set.of());
        List<PositionDeTrace> lot = List.of(position(20, 48.4300), position(0, 48.4489));

        assertThat(traces.ajouter(inf, "inf.a", MARDI, lot)).isEqualTo(2);
        assertThat(traces.ajouter(inf, "inf.a", MARDI, lot)).as("renvoi sans effet").isZero();
        assertThat(traces.de(inf, "inf.a", MARDI)).containsExactly(lot.get(1), lot.get(0));
        assertThat(traces.de(inf, "inf.b", MARDI)).isEmpty();
        assertThat(traces.de(new ContexteAutorisation("autre", nouvelEtablissement(), Set.of(), Set.of()), "inf.a",
                MARDI)).isEmpty();

        assertThat(traces.oublierAvant(inf, MARDI)).isZero();
        assertThat(traces.oublierAvant(inf, MARDI.plusDays(1))).isEqualTo(2);
        assertThat(traces.de(inf, "inf.a", MARDI)).isEmpty();
    }
}
