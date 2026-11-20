package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Port de lecture de la planification (ADR-0040) pour le suivi des services rendus (ADR-0043) : les
 * occurrences prévues, dans l'établissement du contexte, annulées comprises.
 */
public interface OccurrencesPrevues {

    Optional<OccurrencePrevue> occurrence(ContexteAutorisation contexte, UUID identifiant);

    /** Les occurrences des interventions de l'équipe qui touchent la période. */
    List<OccurrencePrevue> deLEquipe(ContexteAutorisation contexte, IdentifiantEquipe equipe, Intervalle periode);
}
