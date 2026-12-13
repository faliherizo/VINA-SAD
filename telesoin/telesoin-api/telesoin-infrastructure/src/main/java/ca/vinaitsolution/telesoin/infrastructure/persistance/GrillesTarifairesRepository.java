package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des versions des grilles tarifaires, consommé par {@link DepotGrillesTarifairesJpa}. */
public interface GrillesTarifairesRepository extends JpaRepository<GrilleTarifaireJpa, UUID> {

    List<GrilleTarifaireJpa> findByEtablissementAndPartenaireOrderByNumeroDesc(String etablissement, UUID partenaire);
}
