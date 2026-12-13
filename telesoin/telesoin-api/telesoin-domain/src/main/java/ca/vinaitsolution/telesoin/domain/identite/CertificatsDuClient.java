package ca.vinaitsolution.telesoin.domain.identite;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * Échéance du certificat qui authentifie la plateforme auprès d'un fournisseur ({@code private_key_jwt}) — port du
 * domaine (ADR-0249).
 */
@FunctionalInterface
public interface CertificatsDuClient {

    /** En deçà, l'écran d'exploitation signale l'échéance prochaine : le temps de renouveler au coffre. */
    Duration PREAVIS = Duration.ofDays(30);

    /** L'échéance du certificat désigné, s'il est fourni au serveur et lisible. */
    Optional<Instant> echeance(ReferenceDeSecret reference);

    /** Ce certificat échoit-il avant la fin du préavis (ou est-il déjà échu) ? */
    static boolean bientotEchu(Instant echeance, Instant maintenant) {
        return !echeance.isAfter(maintenant.plus(PREAVIS));
    }
}
