package ca.vinaitsolution.telesoin.infrastructure.conservation;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

/** Les instants s'inscrivent en UTC, sans fuseau, comme dans le reste du schéma. */
final class Horodatages {

    private Horodatages() {
    }

    static LocalDateTime versBase(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
