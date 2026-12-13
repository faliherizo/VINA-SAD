package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des étapes des routes, consommé par {@link RoutesDesVersions} seul. */
public interface EtapesDeRoutesRepository extends JpaRepository<EtapeDeRouteJpa, EtapeDeRouteJpa.Cle> {

    List<EtapeDeRouteJpa> findByVersionInOrderByVersionAscIntervenantAscRangAsc(Collection<UUID> versions);

    List<EtapeDeRouteJpa> findByVersionAndIntervenantOrderByRangAsc(UUID version, String intervenant);
}
