package ca.vinaitsolution.telesoin.application.rapport;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;

/**
 * Ce que les rapports demandent du catalogue : un module facultatif est-il offert à l'établissement du contexte, ce
 * jour-là (ADR-0166)? Port étroit, rendu par la garde des modules.
 */
@FunctionalInterface
public interface ModulesOfferts {

    boolean estOffert(ContexteAutorisation contexte, CleDeModule module);
}
