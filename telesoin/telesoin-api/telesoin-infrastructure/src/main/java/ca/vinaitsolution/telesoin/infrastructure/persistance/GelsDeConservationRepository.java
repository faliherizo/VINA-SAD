package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des gels de conservation, consommé par {@link DepotGelsDeConservationJpa} seul. */
public interface GelsDeConservationRepository extends JpaRepository<GelDeConservationJpa, UUID> {

    List<GelDeConservationJpa> findByEtablissementOrderByPoseADescIdentifiantAsc(String etablissement);

    Optional<GelDeConservationJpa> findByEtablissementAndIdentifiant(String etablissement, UUID identifiant);
}
