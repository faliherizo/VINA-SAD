package ca.vinaitsolution.telesoin.application.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.ModeDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;

/**
 * Un mécanisme de confirmation d'un service (critère 7.6, ADR-0043) : une stratégie qui dit qui peut
 * l'employer, et sur quelle occurrence. Un mécanisme de plus s'ajoute au registre
 * ({@link MecanismesDeConfirmation}), sans toucher aux autres.
 */
interface MecanismeDeConfirmation {

    ModeDeConfirmation mode();

    /** Vrai si la personne peut confirmer cette occurrence par ce mécanisme. */
    boolean permet(ContexteAutorisation contexte, OccurrencePrevue prevue, AccesAuxServicesRendus acces);

    /** Ce qu'il faut dire à la personne à qui le mécanisme est refusé. */
    String refus();
}
