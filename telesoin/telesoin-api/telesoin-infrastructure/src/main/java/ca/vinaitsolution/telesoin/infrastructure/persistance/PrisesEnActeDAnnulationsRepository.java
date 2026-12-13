package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data de la table de {@link PriseEnActeDAnnulationJpa}, consommé par {@link DepotChangementsDeSituationJpa} seul. */
public interface PrisesEnActeDAnnulationsRepository extends JpaRepository<PriseEnActeDAnnulationJpa, UUID> {
}
