package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des participants des occurrences, consommé par {@link ParticipationsAuxOccurrences} seul. */
public interface ParticipantsDesOccurrencesRepository extends JpaRepository<ParticipantDOccurrenceJpa, UUID> {

    List<ParticipantDOccurrenceJpa> findByEtablissementAndOccurrenceInOrderByAssigneAAscIntervenantAsc(
            String etablissement, Collection<UUID> occurrences);
}
