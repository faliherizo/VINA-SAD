package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des éléments des notes de version, consommé par {@link DepotNotesDeVersionJpa} seul. */
public interface ElementsDeNotesDeVersionRepository
        extends JpaRepository<ElementDeNoteDeVersionJpa, ElementDeNoteDeVersionJpa.Cle> {

    List<ElementDeNoteDeVersionJpa> findAllByOrderByNoteAscRangAsc();

    List<ElementDeNoteDeVersionJpa> findByNoteOrderByRangAsc(UUID note);
}
