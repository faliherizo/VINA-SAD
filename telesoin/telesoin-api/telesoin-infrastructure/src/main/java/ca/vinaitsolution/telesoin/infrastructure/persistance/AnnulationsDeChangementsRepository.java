package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data de la table de {@link AnnulationDeChangementJpa}, consommé par {@link DepotChangementsDeSituationJpa} seul. */
public interface AnnulationsDeChangementsRepository extends JpaRepository<AnnulationDeChangementJpa, UUID> {
}
