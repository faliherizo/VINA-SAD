package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des décisions sur corrections, en ajout seul, consommé par {@link DepotServicesRendusJpa} seul. */
public interface DecisionsSurCorrectionRepository extends JpaRepository<DecisionSurCorrectionJpa, UUID> {

    List<DecisionSurCorrectionJpa> findByEtablissementAndVersionIdIn(String etablissement, Collection<UUID> versions);
}
