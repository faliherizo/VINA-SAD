package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des décisions sur les services déclarés, consommé par {@link DepotServicesDeclaresJpa} seul. */
public interface DecisionsSurServicesDeclaresRepository extends JpaRepository<DecisionSurServiceDeclareJpa, UUID> {
}
