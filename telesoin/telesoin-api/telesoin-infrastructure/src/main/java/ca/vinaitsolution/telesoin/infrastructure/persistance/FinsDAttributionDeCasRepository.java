package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des fins d'attribution de cas, consommé par {@link DepotAttributionsDeCasJpa} seul. */
public interface FinsDAttributionDeCasRepository extends JpaRepository<FinDAttributionDeCasJpa, UUID> {
}
