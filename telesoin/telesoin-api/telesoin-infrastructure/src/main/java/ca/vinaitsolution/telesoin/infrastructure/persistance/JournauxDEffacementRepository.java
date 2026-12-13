package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des journaux d'effacement, consommé par {@link DepotDestructionsJpa} seul. */
public interface JournauxDEffacementRepository extends JpaRepository<JournalDEffacementJpa, UUID> {
}
