package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des tâches réalisées, en ajout seul, consommé par {@link VersionsDesServicesRendus} seul. */
public interface TachesDesServicesRendusRepository extends JpaRepository<TacheDuServiceRenduJpa, UUID> {

    List<TacheDuServiceRenduJpa> findByEtablissementAndVersionIdIn(String etablissement, Collection<UUID> versions);
}
