package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data du journal de la reprise des tracés, consommé par {@link DepotTracesReconstitueesJpa} seul. */
public interface ReprisesDesTracesRepository extends JpaRepository<RepriseDesTracesJpa, UUID> {
}
