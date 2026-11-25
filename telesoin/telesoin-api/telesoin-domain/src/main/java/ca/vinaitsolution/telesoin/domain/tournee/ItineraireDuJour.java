package ca.vinaitsolution.telesoin.domain.tournee;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.time.LocalDate;
import java.util.Optional;

/**
 * Port de lecture de la route planifiée de la personne connectée pour un jour (critère 6.4, ADR-0104) : la dernière
 * version du plan de son équipe, lue par le port des routes. Aucun trajet si elle n'a pas été routée ce jour-là, ou si
 * la route n'a pas de tracé.
 */
@FunctionalInterface
public interface ItineraireDuJour {

    Optional<TrajetDeTournee> de(ContexteAutorisation contexte, LocalDate jour);
}
