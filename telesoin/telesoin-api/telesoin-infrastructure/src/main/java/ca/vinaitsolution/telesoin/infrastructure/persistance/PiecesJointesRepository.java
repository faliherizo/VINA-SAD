package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des pièces jointes, en ajout seul, consommé par {@link DepotPiecesJointesJpa}. */
public interface PiecesJointesRepository extends JpaRepository<PieceJointeJpa, UUID> {

    Optional<PieceJointeJpa> findByIdentifiantAndEtablissement(UUID identifiant, String etablissement);

    List<PieceJointeJpa> findByEtablissementAndUsagerIdOrderByDeposeeLeDescIdentifiantAsc(String etablissement,
                                                                                          UUID usager);
}
