package ca.vinaitsolution.telesoin.application.tournee;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.UUID;

/**
 * Port vers le module des tâches (critère 6.9, ADR-0084) : la décision sur une saisie en conflit achève la tâche
 * de réconciliation que ce conflit avait ouverte, et seulement elle.
 */
@FunctionalInterface
public interface TachesDeReconciliation {

    /**
     * Achève la tâche, avec le constat de la décision.
     *
     * @param fait identifiant client de la saisie, qui a fait naître la tâche
     * @return vrai si la tâche est achevée; faux si elle l'était déjà ou si son cycle de vie ne permet pas de
     *         l'achever d'un seul pas depuis son état — elle s'achève alors depuis la file
     */
    boolean achever(ContexteAutorisation contexte, UUID tache, UUID fait, String constat);
}
