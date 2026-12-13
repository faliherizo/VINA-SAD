package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des imports de démarrage exécutés, en ajout seul, consommé par {@link DepotRapportsDeDemarrageJpa}. */
public interface ImportsDeDemarrageRepository extends JpaRepository<ImportDeDemarrageJpa, UUID> {

    Optional<ImportDeDemarrageJpa> findByIdentifiantAndEtablissement(UUID identifiant, String etablissement);

    List<ImportDeDemarrageJpa> findByEtablissementOrderByExecuteLeDescIdentifiantAsc(String etablissement,
                                                                                     Pageable limite);
}
