package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des pièces nommées par une instruction de destruction, consommé par {@link DepotDestructionsJpa}. */
public interface PiecesViseesParDestructionRepository
        extends JpaRepository<PieceViseeParDestructionJpa, PieceViseeParDestructionJpa.Cle> {

    List<PieceViseeParDestructionJpa> findByInstruction(UUID instruction);
}
