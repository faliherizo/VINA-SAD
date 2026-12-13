package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des interventions planifiées, consommé par {@link InterventionsEtCompetencesRequises} seul. */
public interface InterventionsPlanifieesRepository extends JpaRepository<InterventionPlanifieeJpa, UUID> {

    List<InterventionPlanifieeJpa> findByEtablissementAndIdentifiantIn(String etablissement,
                                                                       Collection<UUID> identifiants);
}
