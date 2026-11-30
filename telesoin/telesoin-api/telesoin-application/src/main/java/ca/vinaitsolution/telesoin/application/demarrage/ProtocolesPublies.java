package ca.vinaitsolution.telesoin.application.demarrage;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;

/**
 * Ce que l'import demande des protocoles : cette version est-elle publiée pour l'établissement du contexte? Port étroit
 * (ADR-0166) : la prise en charge ne dépend pas de la télésurveillance, qui seule rédige et publie les protocoles.
 */
@FunctionalInterface
public interface ProtocolesPublies {

    boolean estPubliee(ContexteAutorisation contexte, String code, int version);
}
