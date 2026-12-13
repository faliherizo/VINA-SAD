package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des décisions sur les factures de prestataires, consommé par {@link DepotFacturationJpa} seul. */
public interface DecisionsSurFacturesRepository extends JpaRepository<DecisionSurFactureJpa, UUID> {
}
