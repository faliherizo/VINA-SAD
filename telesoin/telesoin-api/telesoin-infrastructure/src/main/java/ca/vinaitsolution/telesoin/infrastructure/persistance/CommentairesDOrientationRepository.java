package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des commentaires d'orientations, en ajout seul, consommé par {@link DepotOrientationsJpa} seul. */
public interface CommentairesDOrientationRepository extends JpaRepository<CommentaireDOrientationJpa, UUID> {

    List<CommentaireDOrientationJpa> findByEtablissementAndOrientationIdInOrderByEcritAAscIdentifiantAsc(
            String etablissement, Collection<UUID> orientations);
}
