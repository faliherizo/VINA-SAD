package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des retraits de participants, consommé par {@link ParticipationsAuxOccurrences} seul. */
public interface RetraitsDeParticipantsRepository extends JpaRepository<RetraitDeParticipantJpa, UUID> {

    List<RetraitDeParticipantJpa> findByEtablissementAndOccurrenceInOrderByRetireAAscIntervenantAsc(
            String etablissement, Collection<UUID> occurrences);
}
