package ca.vinaitsolution.telesoin.infrastructure.analytique;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.analytique.EchecsDuFlux;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Échecs du flux retenus par l'instance (ADR-0210) : même contrat que la table partagée. */
@DisplayName("Échecs du flux analytique, en mémoire de l'instance")
class EchecsDuFluxEnMemoireTest implements ContratDesEchecsDuFlux {

    private final EchecsDuFluxEnMemoire echecs = new EchecsDuFluxEnMemoire();

    @Override
    public EchecsDuFlux echecs() {
        return echecs;
    }

    @Test
    @DisplayName("des échecs notés en parallèle sur une même clé sont tous retenus")
    void concurrence() throws Exception {
        Instant t0 = Instant.parse("2026-12-10T10:00:00Z");
        ExecutorService fils = Executors.newFixedThreadPool(8);
        try {
            List<Future<?>> taches = new ArrayList<>();
            for (int rang = 0; rang < 200; rang++) {
                Instant moment = t0.plusMillis(rang);
                taches.add(fils.submit(() -> echecs.noter("cle", moment, t0.minusSeconds(1))));
            }
            for (Future<?> tache : taches) {
                tache.get();
            }
        } finally {
            fils.shutdown();
        }

        assertThat(echecs.depuis("cle", t0.minusSeconds(1))).hasSize(200).isSorted();
    }
}
