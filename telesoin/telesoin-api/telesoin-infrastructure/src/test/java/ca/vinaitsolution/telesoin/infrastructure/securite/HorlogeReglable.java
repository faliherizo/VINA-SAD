package ca.vinaitsolution.telesoin.infrastructure.securite;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** Horloge d'essai que l'on avance à la main : l'expiration et l'inactivité s'éprouvent sans attendre. */
public final class HorlogeReglable extends Clock {

    private volatile Instant maintenant;

    public HorlogeReglable(Instant depart) {
        this.maintenant = depart;
    }

    public void avancer(Duration duree) {
        maintenant = maintenant.plus(duree);
    }

    @Override
    public Instant instant() {
        return maintenant;
    }

    @Override
    public ZoneId getZone() {
        return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return this;
    }
}
