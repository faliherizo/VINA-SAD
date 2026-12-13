package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;

/**
 * Port (US-650, ADR-0244) : consigne l'accord explicite à la finalité « portail » que l'usager a donné en cochant la
 * case de sa demande d'accès — source « demande de l'usager » —, recueilli par qui accepte la demande.
 */
@FunctionalInterface
public interface AccordDeLaDemande {

    void consigner(ContexteAutorisation contexte, IdentifiantUsager usager);
}
