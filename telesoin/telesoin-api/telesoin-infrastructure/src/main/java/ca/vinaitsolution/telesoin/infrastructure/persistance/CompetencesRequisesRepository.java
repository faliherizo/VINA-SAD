package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des compétences requises, consommé par {@link InterventionsEtCompetencesRequises} seul. */
public interface CompetencesRequisesRepository extends JpaRepository<CompetenceRequiseJpa, UUID> {

    List<CompetenceRequiseJpa> findByEtablissementAndInterventionIn(String etablissement,
                                                                    Collection<UUID> interventions);
}
