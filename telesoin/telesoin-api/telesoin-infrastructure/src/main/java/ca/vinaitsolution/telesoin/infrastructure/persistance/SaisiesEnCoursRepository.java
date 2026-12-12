package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des saisies progressives de formulaires, consommé par {@link DepotSaisiesEnCoursJpa} seul. */
public interface SaisiesEnCoursRepository extends JpaRepository<SaisieEnCoursJpa, UUID> {

    Optional<SaisieEnCoursJpa> findByIdentifiantAndEtablissement(UUID identifiant, String etablissement);

    List<SaisieEnCoursJpa> findByEtablissementAndUsagerIdOrderByModifieeADescIdentifiantAsc(String etablissement,
                                                                                            UUID usager, Limit limite);
}
