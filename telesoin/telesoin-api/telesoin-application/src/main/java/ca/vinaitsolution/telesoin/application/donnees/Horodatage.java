package ca.vinaitsolution.telesoin.application.donnees;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Horloge et générateur d'identifiants, injectés ensemble : les essais fixent l'un et l'autre, et
 * l'horloge porte le fuseau des établissements, dans lequel se lisent les délais de l'organisme.
 */
public record Horodatage(Clock horloge, Supplier<UUID> identifiants) {

    public Instant maintenant() {
        return horloge.instant();
    }

    public UUID nouvelIdentifiant() {
        return identifiants.get();
    }
}
