package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des portées des accès de soutien, consommé par {@link DepotAccesDeSoutienJpa} seul. */
public interface PorteesDAccesDeSoutienRepository
        extends JpaRepository<PorteeDAccesDeSoutienJpa, PorteeDAccesDeSoutienJpa.Cle> {

    List<PorteeDAccesDeSoutienJpa> findByAcces(UUID acces);
}
