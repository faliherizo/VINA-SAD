package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des décisions sur les doublons d'usagers, consommé par {@link DepotDoublonsDUsagersJpa} seul. */
public interface DecisionsSurDoublonsRepository extends JpaRepository<DecisionSurDoublonJpa, DecisionSurDoublonJpa.Cle> {

    List<DecisionSurDoublonJpa> findByEtablissementAndDoublonInOrderByDoublonAscRangAsc(String etablissement,
                                                                                         Collection<UUID> doublons);
}
