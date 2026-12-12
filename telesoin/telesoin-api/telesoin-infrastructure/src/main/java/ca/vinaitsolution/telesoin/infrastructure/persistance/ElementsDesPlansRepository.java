package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des éléments des versions de plans, en ajout seul, consommé par {@link VersionsDesPlans}. */
public interface ElementsDesPlansRepository extends JpaRepository<ElementDuPlanJpa, RangDansLaVersion> {

    List<ElementDuPlanJpa> findByEtablissementAndVersionIdInOrderByRangAsc(String etablissement, Collection<UUID> versions);
}
