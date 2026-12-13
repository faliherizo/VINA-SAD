package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des éléments des transferts de charge, consommé par {@link DepotContinuiteJpa} seul. */
public interface ElementsTransferesRepository extends JpaRepository<ElementTransfereJpa, UUID> {

    List<ElementTransfereJpa> findByEtablissementAndTransfertInOrderByTransfertAscRangAsc(String etablissement,
                                                                                          Collection<UUID> transferts);
}
