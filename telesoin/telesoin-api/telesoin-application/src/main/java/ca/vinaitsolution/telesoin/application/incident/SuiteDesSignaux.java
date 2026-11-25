package ca.vinaitsolution.telesoin.application.incident;

import ca.vinaitsolution.telesoin.domain.incident.SignalDAlerte;

/**
 * Ce qui suit la réception d'un signal d'alerte valide (ADR-0105) : la billetterie du soutien en ouvre ou en complète
 * une demande. Appelée pour chaque signal reçu, nouveau ou répété — une réalisation est donc idempotente, et une
 * notification que la supervision renvoie après un échec rattrape ce qui manquait.
 */
@FunctionalInterface
public interface SuiteDesSignaux {

    /** Aucune suite : le registre des incidents seul. */
    SuiteDesSignaux AUCUNE = signal -> { };

    void signalRecu(SignalDAlerte signal);
}
