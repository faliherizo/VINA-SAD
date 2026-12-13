package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des retraits de pièces jointes, en ajout seul, consommé par {@link DepotPiecesJointesJpa}. */
public interface RetraitsDePiecesJointesRepository extends JpaRepository<RetraitDePieceJointeJpa, UUID> {

    List<RetraitDePieceJointeJpa> findByEtablissementAndPieceIdIn(String etablissement, Collection<UUID> pieces);
}
