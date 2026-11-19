package ca.vinaitsolution.telesoin.application.questionnaire;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.questionnaire.SituationDeSaisie;

/**
 * Lecture de la situation dans laquelle un formulaire serait rempli (critère 4.9) : qui, à quel
 * titre, pour quel usager, dans quel contexte d'intervention.
 */
@FunctionalInterface
public interface SituationsDeSaisie {

    /** Situation inconnue : seuls les outils sans règle d'applicabilité s'y appliquent. */
    SituationsDeSaisie INCONNUE = (contexte, usager, contexteDIntervention) -> SituationDeSaisie.inconnue();

    /**
     * @param contexteDIntervention code de valeur du référentiel « contexte-d-intervention » que
     *                              l'intervenante déclare, ou {@code null}
     */
    SituationDeSaisie situation(ContexteAutorisation contexte, IdentifiantUsager usager, String contexteDIntervention);
}
