package ca.vinaitsolution.telesoin.domain.identite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Devis 18.13 (US-508, ADR-0130) — une tentative sur compte inconnu, telle que le registre la rend. */
@DisplayName("Tentative sur compte inconnu (Devis 18.13)")
class TentativeSurCompteInconnuTest {

    private static final UUID ID = new UUID(5, 1);
    private static final Instant LE = Instant.parse("2026-11-20T14:00:00Z");
    private static final String EMPREINTE = "ab".repeat(32);

    @Test
    @DisplayName("porte son identifiant, son instant, l'empreinte HMAC-SHA256, sa voie et ses répétitions")
    void complete() {
        TentativeSurCompteInconnu tentative = new TentativeSurCompteInconnu(ID, LE, EMPREINTE, "mot-de-passe", 3);
        assertThat(tentative.repetitions()).isEqualTo(3);
        assertThat(tentative.empreinte()).isEqualTo(EMPREINTE);
    }

    @Test
    @DisplayName("toute partie manquante, une empreinte qui n'en est pas une, ou aucune répétition : refusées")
    void gardes() {
        assertThatThrownBy(() -> new TentativeSurCompteInconnu(null, LE, EMPREINTE, "v", 1))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new TentativeSurCompteInconnu(ID, null, EMPREINTE, "v", 1))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new TentativeSurCompteInconnu(ID, LE, null, "v", 1))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new TentativeSurCompteInconnu(ID, LE, "personne.x", "v", 1))
                .as("jamais un identifiant en clair").isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new TentativeSurCompteInconnu(ID, LE, EMPREINTE, null, 1))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new TentativeSurCompteInconnu(ID, LE, EMPREINTE, " ", 1))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new TentativeSurCompteInconnu(ID, LE, EMPREINTE, "v", 0))
                .isInstanceOf(RegleMetierViolee.class);
    }
}
