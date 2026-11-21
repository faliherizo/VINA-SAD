package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import java.util.List;
import java.util.Set;

/**
 * Port de lecture de la planification (ADR-0040, ADR-0044) pour le suivi des interventions (critère 5.6 du
 * Devis, ADR-0051) : les occurrences de l'équipe, assignées ou non, et celles où l'un de ses membres est
 * assigné, qui touchent la période, annulées et suspendues comprises.
 */
public interface InterventionsASuivre {

    List<InterventionASuivre> deLEquipe(ContexteAutorisation contexte, IdentifiantEquipe equipe, Set<String> membres,
                                        Intervalle periode);
}
