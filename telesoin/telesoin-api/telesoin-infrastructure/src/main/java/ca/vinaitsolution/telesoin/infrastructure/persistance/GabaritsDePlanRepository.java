package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des versions des gabarits de plan, en ajout seul, consommé par {@link DepotGabaritsDePlanJpa}. */
public interface GabaritsDePlanRepository extends JpaRepository<GabaritDePlanJpa, UUID> {

    List<GabaritDePlanJpa> findByEtablissementOrderByCodeAscVersionAsc(String etablissement);

    Optional<GabaritDePlanJpa> findFirstByEtablissementAndCodeOrderByVersionDesc(String etablissement, String code);

    Optional<GabaritDePlanJpa> findByEtablissementAndCodeAndVersion(String etablissement, String code, int version);
}
