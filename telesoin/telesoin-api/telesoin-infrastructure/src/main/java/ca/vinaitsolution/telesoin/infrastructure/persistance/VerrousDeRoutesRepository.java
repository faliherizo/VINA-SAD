package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des verrous du répartiteur, consommé par {@link DepotRoutesJpa} seul. */
public interface VerrousDeRoutesRepository extends JpaRepository<VerrouDeRouteJpa, UUID> {

    /** Les verrous de ces interventions, le plus récent d'abord pour chacune. */
    List<VerrouDeRouteJpa> findByEtablissementAndOccurrenceInOrderByOccurrenceAscLeDescIdentifiantAsc(
            String etablissement, Collection<UUID> occurrences);
}
