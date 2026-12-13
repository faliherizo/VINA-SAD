package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des décisions sur les faits reçus d'I-CLSC, consommé par {@link DepotFaitsICLSCJpa} seul. */
public interface DecisionsSurFaitsICLSCRepository extends JpaRepository<DecisionSurFaitICLSCJpa, UUID> {
}
