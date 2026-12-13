package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des rapports d'épuration, consommé par {@link DepotEpurationsJpa} seul. */
public interface RapportsDEpurationRepository extends JpaRepository<RapportDEpurationJpa, UUID> {

    Optional<RapportDEpurationJpa> findByEtablissementAndProposition(String etablissement, UUID proposition);
}
