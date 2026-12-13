package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.conservation.FaitsDeLUsager;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Les dates d'un usager telles que la base les rend (projection JPQL de {@link FaitsDeConservationRepository}), avant
 * d'en tirer la dernière activité : le plus récent de l'inscription, de la dernière modification de la fiche et de la
 * dernière entrée du journal qui le désigne. Le maximum se prend ici plutôt qu'en SQL, faute d'un {@code greatest}
 * commun aux deux SGBD.
 */
public record FaitsLusDeLUsager(UUID usager, Instant inscription, Instant modification, Instant dernierActeAuJournal,
                                Instant finDesEpisodes, long episodesOuverts) {

    FaitsDeLUsager versDomaine() {
        Instant derniereActivite = Stream.of(inscription, modification, dernierActeAuJournal)
                .filter(instant -> instant != null).max(Instant::compareTo).orElseThrow();
        return new FaitsDeLUsager(usager, inscription, derniereActivite,
                episodesOuverts > 0 ? Optional.empty() : Optional.ofNullable(finDesEpisodes));
    }
}
