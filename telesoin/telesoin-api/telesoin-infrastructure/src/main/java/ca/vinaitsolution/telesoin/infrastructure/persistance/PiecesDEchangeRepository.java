package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des pièces jointes aux messages d'échange, consommé par {@link DepotEchangesJpa} seul. */
public interface PiecesDEchangeRepository extends JpaRepository<PieceDEchangeJpa, UUID> {

    List<PieceDEchangeJpa> findByEtablissementAndMessageInOrderByNomAscIdentifiantAsc(String etablissement,
                                                                                      Collection<UUID> messages);
}
