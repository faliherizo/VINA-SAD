package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data du journal des saisies de terrain, consommé par {@link DepotOperationsDeTerrainJpa} seul. */
public interface OperationsDeTerrainRepository extends JpaRepository<OperationDeTerrainJpa, UUID> {

    Optional<OperationDeTerrainJpa> findByEtablissementAndIntervenantAndIdentifiantClient(String etablissement,
                                                                                         String intervenant,
                                                                                         UUID identifiantClient);
}
