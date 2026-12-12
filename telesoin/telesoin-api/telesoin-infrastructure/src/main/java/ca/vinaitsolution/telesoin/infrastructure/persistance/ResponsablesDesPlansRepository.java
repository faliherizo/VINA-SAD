package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des responsables des versions de plans, en ajout seul, consommé par {@link VersionsDesPlans}. */
public interface ResponsablesDesPlansRepository extends JpaRepository<ResponsableDuPlanJpa, ResponsableDuPlanJpa.Cle> {

    List<ResponsableDuPlanJpa> findByEtablissementAndVersionIdInOrderByRangAsc(String etablissement,
                                                                              Collection<UUID> versions);
}
