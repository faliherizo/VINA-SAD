package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des éléments des propositions d'épuration, consommé par {@link DepotEpurationsJpa} seul. */
public interface ElementsDEpurationRepository extends JpaRepository<ElementDEpurationJpa, RangDansLaProposition> {

    List<ElementDEpurationJpa> findByEtablissementOrderByPropositionAscRangAsc(String etablissement);

    List<ElementDEpurationJpa> findByEtablissementAndPropositionOrderByRangAsc(String etablissement, UUID proposition);
}
