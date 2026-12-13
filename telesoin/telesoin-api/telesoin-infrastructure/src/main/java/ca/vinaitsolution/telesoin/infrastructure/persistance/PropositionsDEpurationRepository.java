package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des propositions d'épuration, consommé par {@link DepotEpurationsJpa} seul. */
public interface PropositionsDEpurationRepository extends JpaRepository<PropositionDEpurationJpa, UUID> {

    List<PropositionDEpurationJpa> findByEtablissementOrderByProposeeADescIdentifiantAsc(String etablissement);

    Optional<PropositionDEpurationJpa> findByEtablissementAndIdentifiant(String etablissement, UUID identifiant);
}
