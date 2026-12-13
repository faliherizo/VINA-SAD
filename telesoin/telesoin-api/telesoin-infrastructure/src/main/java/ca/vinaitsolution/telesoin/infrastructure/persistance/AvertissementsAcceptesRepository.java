package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des avertissements acceptés à l'assignation, consommé par {@link ParticipationsAuxOccurrences}. */
public interface AvertissementsAcceptesRepository extends JpaRepository<AvertissementAccepteJpa, UUID> {

    List<AvertissementAccepteJpa> findByEtablissementAndParticipantInOrderByRangAsc(String etablissement,
                                                                                    Collection<UUID> participants);
}
