package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.Collection;
import java.util.List;
import java.util.Set;

/**
 * Port des évaluations du RSIPA versées au dossier (addenda 1, Q13; ADR-0177), en ajout seul et bornées à
 * l'établissement du contexte.
 */
public interface DepotEvaluationsRsipa {

    /**
     * Verse les évaluations; une évaluation dont l'empreinte est déjà dans l'établissement est ignorée, même versée
     * au même instant par un autre import.
     *
     * @return les empreintes réellement versées
     */
    Set<String> verser(List<EvaluationRsipa> evaluations);

    /** Les évaluations de l'usager, la plus récemment évaluée d'abord. */
    List<EvaluationRsipa> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager);

    /** Parmi ces empreintes, celles que l'établissement a déjà reçues. */
    Set<String> dejaVersees(ContexteAutorisation contexte, Collection<String> empreintes);
}
