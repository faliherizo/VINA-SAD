package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des interventions laissées hors des routes, consommé par {@link DepotRoutesJpa} seul. */
public interface InterventionsNonAffecteesRepository
        extends JpaRepository<InterventionNonAffecteeJpa, InterventionNonAffecteeJpa.Cle> {

    List<InterventionNonAffecteeJpa> findByVersionOrderByOccurrenceAsc(UUID version);
}
