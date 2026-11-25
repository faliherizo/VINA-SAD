package ca.vinaitsolution.telesoin.domain.planification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Une anomalie relevée d'un passage à l'autre de la veille (critère 6.7, ADR-0117). */
@DisplayName("Anomalie relevée (critère 6.7, ADR-0117)")
class AnomalieReleveeTest {

    private static final Instant DEMAIN = Instant.parse("2026-11-26T14:00:00Z");
    private static final Instant MIDI = Instant.parse("2026-11-25T17:00:00Z");

    private final AnomalieRelevee apparue = AnomalieRelevee.apparue("e", DEMAIN);

    @Test
    @DisplayName("tant qu'elle dure, le rang ne change pas et la clé est l'empreinte")
    void dure() {
        assertThat(apparue.relevee(DEMAIN)).isEqualTo(apparue);
        assertThat(apparue.cle()).isEqualTo("e");
        assertThat(apparue.dejaSignalee(MIDI)).isTrue();
    }

    @Test
    @DisplayName("résolue puis revenue, elle prend le rang suivant; un signalement d'avant ne vaut plus")
    void revient() {
        AnomalieRelevee resolue = apparue.resolue(MIDI);
        assertThat(resolue.enCours()).isFalse();
        assertThat(resolue.resolue(DEMAIN)).as("déjà résolue : l'instant reste le premier").isEqualTo(resolue);

        AnomalieRelevee revenue = resolue.relevee(DEMAIN);
        assertThat(revenue.rang()).isEqualTo(2);
        assertThat(revenue.cle()).isEqualTo("e:2");
        assertThat(revenue.dejaSignalee(MIDI)).isFalse();
        assertThat(revenue.dejaSignalee(MIDI.plusSeconds(1))).isTrue();
    }

    @Test
    @DisplayName("ce qui n'a pas de sens est refusé")
    void refuse() {
        assertThatThrownBy(() -> AnomalieRelevee.apparue(null, DEMAIN)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> AnomalieRelevee.apparue(" ", DEMAIN)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> AnomalieRelevee.apparue("e", null)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new AnomalieRelevee("e", 0, Optional.empty(), true, DEMAIN))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new AnomalieRelevee("e", 1, null, false, DEMAIN))
                .isInstanceOf(RegleMetierViolee.class);
    }
}
