package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des en-têtes des plans d'intervention, en ajout seul, consommé par {@link DepotPlansDInterventionJpa}. */
public interface PlansDInterventionRepository extends JpaRepository<PlanDInterventionJpa, UUID> {

    Optional<PlanDInterventionJpa> findByIdentifiantAndEtablissement(UUID identifiant, String etablissement);

    List<PlanDInterventionJpa> findByEtablissementAndUsagerId(String etablissement, UUID usager);
}
