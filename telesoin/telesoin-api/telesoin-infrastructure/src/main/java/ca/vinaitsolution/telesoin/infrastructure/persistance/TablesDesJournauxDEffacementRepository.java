package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data du détail des journaux d'effacement, consommé par {@link DepotDestructionsJpa} seul. */
public interface TablesDesJournauxDEffacementRepository
        extends JpaRepository<TableDuJournalDEffacementJpa, TableDuJournalDEffacementJpa.Cle> {

    List<TableDuJournalDEffacementJpa> findByInstructionOrderByNomTableAsc(UUID instruction);
}
