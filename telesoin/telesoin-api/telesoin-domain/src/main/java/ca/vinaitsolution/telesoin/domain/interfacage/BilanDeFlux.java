package ca.vinaitsolution.telesoin.domain.interfacage;

import java.time.Instant;
import java.util.Optional;

/**
 * Le bilan d'un flux sur une période, tel que le tableau de suivi des interfaces le montre (critère 19.12) : volumes
 * par statut courant, doublons et reprises, délais de réception, dernier message reçu.
 */
public record BilanDeFlux(String flux, DirectionDeMessage direction, long recus, long traites, long enErreur,
                          long rejetes, long doublons, long reprises, Optional<Long> delaiMoyenMs,
                          Optional<Long> delaiMaximalMs, Optional<Instant> dernierRecu) {

    public BilanDeFlux {
        delaiMoyenMs = delaiMoyenMs == null ? Optional.empty() : delaiMoyenMs;
        delaiMaximalMs = delaiMaximalMs == null ? Optional.empty() : delaiMaximalMs;
        dernierRecu = dernierRecu == null ? Optional.empty() : dernierRecu;
    }
}
