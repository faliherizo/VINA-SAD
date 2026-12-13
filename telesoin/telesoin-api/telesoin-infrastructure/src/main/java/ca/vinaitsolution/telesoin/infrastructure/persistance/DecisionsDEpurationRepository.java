package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des décisions sur les propositions d'épuration, consommé par {@link DepotEpurationsJpa} seul. */
public interface DecisionsDEpurationRepository extends JpaRepository<DecisionDEpurationJpa, UUID> {

    List<DecisionDEpurationJpa> findByEtablissement(String etablissement);

    Optional<DecisionDEpurationJpa> findByEtablissementAndProposition(String etablissement, UUID proposition);
}
