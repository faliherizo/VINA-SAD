package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des versions du calendrier de conservation, consommé par {@link DepotCalendrierDeConservationJpa}. */
public interface ReglesDeConservationRepository extends JpaRepository<RegleDeConservationJpa, UUID> {

    List<RegleDeConservationJpa> findByEtablissementOrderByCategorieValeurIdAscVersionAsc(String etablissement);

    boolean existsByEtablissementAndCategorieValeurIdAndVersion(String etablissement, UUID categorie, int version);
}
