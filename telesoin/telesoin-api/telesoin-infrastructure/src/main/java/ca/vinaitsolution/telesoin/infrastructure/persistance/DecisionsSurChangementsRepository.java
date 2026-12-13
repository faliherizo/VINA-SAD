package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data de la table de {@link DecisionSurChangementJpa}, consommé par {@link DepotChangementsDeSituationJpa} seul. */
public interface DecisionsSurChangementsRepository extends JpaRepository<DecisionSurChangementJpa, UUID> {
}
