package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des notes de version, consommé par {@link DepotNotesDeVersionJpa} seul. */
public interface NotesDeVersionRepository extends JpaRepository<NoteDeVersionJpa, UUID> {

    List<NoteDeVersionJpa> findAllByOrderByDateDEffetDescNumeroDeVersionDesc();
}
