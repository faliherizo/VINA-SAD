package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des étapes figées sur les documents signés, consommé par {@link DepotDossiersDeSignatureJpa}. */
public interface EtapesDesDocumentsSignesRepository extends JpaRepository<EtapeDeDocumentSigneJpa, RangDansLeCircuit> {

    List<EtapeDeDocumentSigneJpa> findByPorteurInOrderByPorteurAscRangAsc(Collection<UUID> documents);
}
