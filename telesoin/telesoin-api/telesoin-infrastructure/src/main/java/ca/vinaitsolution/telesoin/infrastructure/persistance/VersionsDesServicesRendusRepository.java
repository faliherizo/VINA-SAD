package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des versions de services rendus, en ajout seul, consommé par {@link VersionsDesServicesRendus}. */
public interface VersionsDesServicesRendusRepository extends JpaRepository<VersionDuServiceRenduJpa, UUID> {

    List<VersionDuServiceRenduJpa> findByEtablissementAndServiceRenduIdInOrderByServiceRenduIdAscNumeroAsc(
            String etablissement, Collection<UUID> services);
}
