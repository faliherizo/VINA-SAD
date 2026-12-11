package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data du suivi de la médication, consommé par {@link DepotObservationsDeLaMedicationJpa} seul. */
public interface ObservationsDeLaMedicationRepository extends JpaRepository<ObservationDeLaMedicationJpa, UUID> {

    List<ObservationDeLaMedicationJpa> findByEtablissementAndUsagerIdOrderByConsigneeLeAscIdentifiantAsc(
            String etablissement, UUID usager);
}
