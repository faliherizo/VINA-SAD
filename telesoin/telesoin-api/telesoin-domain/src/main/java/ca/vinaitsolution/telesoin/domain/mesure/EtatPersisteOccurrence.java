package ca.vinaitsolution.telesoin.domain.mesure;

import java.time.Instant;
import java.util.UUID;

/** Instantané de l'état d'une occurrence attendue, pour la reconstitution depuis la persistance. */
public record EtatPersisteOccurrence(
        StatutMesureAttendue statut,
        Instant resolueA,
        UUID mesureRattachee,
        Instant basculeRetroactiveA) {
}
