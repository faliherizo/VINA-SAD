package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des décisions sur les pièces déposées, consommé par {@link DepotPiecesDeposeesJpa} seul. */
public interface DecisionsSurPiecesDeposeesRepository extends JpaRepository<DecisionSurPieceDeposeeJpa, UUID> {
}
