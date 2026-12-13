package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des résultats d'épuration, consommé par {@link DepotEpurationsJpa} seul. */
public interface ResultatsDEpurationRepository extends JpaRepository<ResultatDEpurationJpa, RangDansLaProposition> {

    List<ResultatDEpurationJpa> findByEtablissementAndPropositionOrderByRangAsc(String etablissement, UUID proposition);
}
