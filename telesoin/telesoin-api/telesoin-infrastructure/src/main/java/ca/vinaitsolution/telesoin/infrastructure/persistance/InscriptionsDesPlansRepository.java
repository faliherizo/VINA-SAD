package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des inscriptions en registre des versions de plans, en ajout seul, consommé par {@link VersionsDesPlans}. */
public interface InscriptionsDesPlansRepository extends JpaRepository<InscriptionDuPlanJpa, RangDansLaVersion> {

    List<InscriptionDuPlanJpa> findByEtablissementAndVersionIdInOrderByRangAsc(String etablissement, Collection<UUID> versions);
}
