package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des levées de gel, consommé par {@link DepotGelsDeConservationJpa} seul. */
public interface LeveesDeGelRepository extends JpaRepository<LeveeDeGelJpa, UUID> {

    List<LeveeDeGelJpa> findByEtablissement(String etablissement);

    Optional<LeveeDeGelJpa> findByEtablissementAndGel(String etablissement, UUID gel);
}
