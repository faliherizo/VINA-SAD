package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des retraits des partenaires nommés aux plans, consommé par {@link RetraitsDesPlansPartages}. */
public interface RetraitsDeNominationsAuxPlansRepository extends JpaRepository<RetraitDePartenaireAuPlanJpa, UUID> {
}
