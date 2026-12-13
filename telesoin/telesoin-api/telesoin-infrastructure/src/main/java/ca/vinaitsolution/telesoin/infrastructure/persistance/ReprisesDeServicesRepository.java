package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des reprises de services, consommé par {@link DepotContinuiteJpa} seul. */
public interface ReprisesDeServicesRepository extends JpaRepository<RepriseDeServicesJpa, UUID> {
}
