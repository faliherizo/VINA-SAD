package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des retraits des accès des partenaires aux plans, consommé par {@link RetraitsDesPlansPartages}. */
public interface RetraitsDAccesAuxPlansRepository extends JpaRepository<RetraitDAccesAuPlanJpa, UUID> {
}
