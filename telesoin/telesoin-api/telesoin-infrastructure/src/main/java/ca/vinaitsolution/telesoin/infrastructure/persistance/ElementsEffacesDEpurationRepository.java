package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des éléments effacés par une épuration, consommé par {@link DepotEpurationsJpa} seul. */
public interface ElementsEffacesDEpurationRepository
        extends JpaRepository<ElementEffaceDEpurationJpa, OrdreDansLeResultat> {

    List<ElementEffaceDEpurationJpa> findByEtablissementAndPropositionOrderByRangAscOrdreAsc(String etablissement,
                                                                                             UUID proposition);
}
