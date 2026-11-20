package ca.vinaitsolution.telesoin.domain.tournee;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.UUID;

/**
 * Port d'écriture vers le module des tâches (critère 6.9 du Devis, ADR-0050) : une saisie en conflit ouvre
 * une tâche de réconciliation portée par l'équipe de l'occurrence, dédupliquée sur l'identifiant client de
 * la saisie — un lot renvoyé n'en ouvre pas une seconde.
 */
@FunctionalInterface
public interface ReconciliationsDeTerrain {

    /** Ouvre la tâche et rend son identifiant. */
    UUID ouvrir(ContexteAutorisation contexte, UUID occurrence, String libelle, UUID identifiantClient);
}
