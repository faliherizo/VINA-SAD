package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Dépôt Spring Data des retraits de versions de formulaires, en ajout seul, consommé par
 * {@link DepotRetraitsDeVersionsJpa}.
 */
public interface RetraitsDeQuestionnairesRepository extends JpaRepository<RetraitDeQuestionnaireJpa, UUID> {

    List<RetraitDeQuestionnaireJpa> findByEtablissementAndCodeOrderByVersionAsc(String etablissement, String code);

    boolean existsByEtablissementAndCodeAndVersionAndEffectifALessThanEqual(String etablissement, String code,
                                                                            int version, Instant aLaDate);
}
