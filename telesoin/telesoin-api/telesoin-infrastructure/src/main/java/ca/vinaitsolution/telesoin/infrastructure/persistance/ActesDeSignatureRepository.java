package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des actes de signature, en ajout seul, consommé par {@link DepotDossiersDeSignatureJpa}. */
public interface ActesDeSignatureRepository extends JpaRepository<ActeDeSignatureJpa, UUID> {

    List<ActeDeSignatureJpa> findByDocumentSigneIn(Collection<UUID> documents);
}
