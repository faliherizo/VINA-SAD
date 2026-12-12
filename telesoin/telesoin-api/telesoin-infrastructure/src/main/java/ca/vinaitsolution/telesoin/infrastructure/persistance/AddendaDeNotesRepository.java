package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des addenda de notes d'intervention, en ajout seul, consommé par {@link DepotInterventionsJpa}. */
public interface AddendaDeNotesRepository extends JpaRepository<AddendaDeNoteJpa, UUID> {

    List<AddendaDeNoteJpa> findByEtablissementAndNoteIdInOrderByConsigneAAscIdentifiantAsc(String etablissement,
                                                                                           Collection<UUID> notes);
}
