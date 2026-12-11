package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des preuves de confirmation, en ajout seul, consommé par {@link VersionsDesServicesRendus} seul. */
public interface PreuvesDeConfirmationRepository extends JpaRepository<PreuveDeConfirmationJpa, UUID> {

    List<PreuveDeConfirmationJpa> findByEtablissementAndVersionIdIn(String etablissement, Collection<UUID> versions);
}
