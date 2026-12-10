package ca.vinaitsolution.telesoin.infrastructure.analytique;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.analytique.EchecsDuFlux;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat de {@link EchecsDuFlux}, exécuté contre chaque implantation (ADR-0210) : celle de l'instance ici, la
 * partagée sur PostgreSQL réel dans le module d'assemblage.
 *
 * <p>Une interface plutôt qu'une classe abstraite : l'essai sur PostgreSQL hérite déjà de son socle.
 */
public interface ContratDesEchecsDuFlux {

    EchecsDuFlux echecs();

    private static String cle() {
        return "essai-" + UUID.randomUUID();
    }

    private static Instant maintenant() {
        return Instant.now().truncatedTo(ChronoUnit.MILLIS);
    }

    @Test
    @DisplayName("contrat : rend les échecs postérieurs à la limite, du plus ancien au plus récent")
    default void echecsDansLOrdre() {
        String cle = cle();
        Instant t0 = maintenant();
        Instant avant = t0.minus(Duration.ofHours(1));

        echecs().noter(cle, t0.plusSeconds(2), avant);
        echecs().noter(cle, t0, avant);
        echecs().noter(cle, t0.plusSeconds(1), avant);

        assertThat(echecs().depuis(cle, avant)).containsExactly(t0, t0.plusSeconds(1), t0.plusSeconds(2));
        assertThat(echecs().depuis(cle, t0)).as("la limite est exclue").containsExactly(t0.plusSeconds(1),
                t0.plusSeconds(2));
    }

    @Test
    @DisplayName("contrat : deux clés ne partagent jamais leurs échecs; effacer une clé laisse l'autre")
    default void clesSeparees() {
        String cle = cle();
        String autre = cle();
        Instant t0 = maintenant();
        Instant avant = t0.minus(Duration.ofHours(1));

        echecs().noter(cle, t0, avant);
        echecs().noter(autre, t0, avant);
        echecs().noter(autre, t0.plusSeconds(1), avant);
        echecs().effacer(autre);

        assertThat(echecs().depuis(cle, avant)).containsExactly(t0);
        assertThat(echecs().depuis(autre, avant)).isEmpty();
        assertThat(echecs().depuis(cle(), avant)).as("clé inconnue").isEmpty();
    }

    @Test
    @DisplayName("contrat : noter un échec oublie, toutes clés confondues, ceux qui ne sont plus dans la fenêtre")
    default void oubliDesAnciens() {
        String ancienne = cle();
        String recente = cle();
        Instant t0 = maintenant();
        Instant longtemps = t0.minus(Duration.ofDays(1));

        echecs().noter(ancienne, longtemps, longtemps.minusSeconds(1));
        echecs().noter(recente, t0, longtemps);

        assertThat(echecs().depuis(ancienne, longtemps.minusSeconds(10))).as("oublié au passage de l'échec suivant")
                .isEmpty();
        assertThat(echecs().depuis(recente, longtemps.minusSeconds(10))).containsExactly(t0);
    }
}
