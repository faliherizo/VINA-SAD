package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Dépôt Spring Data des rattachements des services déclarés aux services rendus, consommé par
 * {@link DepotServicesDeclaresJpa} seul.
 */
public interface RattachementsDeServicesDeclaresRepository
        extends JpaRepository<RattachementDeServiceDeclareJpa, UUID> {
}
