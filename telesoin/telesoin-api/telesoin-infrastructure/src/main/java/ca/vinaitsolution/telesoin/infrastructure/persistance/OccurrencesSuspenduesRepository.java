package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des occurrences touchées par les suspensions, consommé par {@link DepotContinuiteJpa} seul. */
public interface OccurrencesSuspenduesRepository extends JpaRepository<OccurrenceSuspendueJpa, UUID> {

    List<OccurrenceSuspendueJpa> findByEtablissementAndSuspensionInOrderByIdentifiantAsc(String etablissement,
                                                                                         Collection<UUID> suspensions);
}
