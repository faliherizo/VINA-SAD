package ca.vinaitsolution.telesoin.domain.journal;

import java.time.Instant;
import java.util.Optional;

/**
 * Premier endroit où la chaîne du journal ne se vérifie plus.
 *
 * @param rang      rang de l'entrée en cause — pour une fin tronquée, le premier rang manquant
 * @param survenuA  date de l'entrée en cause; absente quand l'entrée elle-même manque
 */
public record Rupture(long rang, MotifDeRupture motif, Instant survenuA) {

    public Optional<Instant> survenuAEventuel() {
        return Optional.ofNullable(survenuA);
    }
}
