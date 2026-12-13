package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des heures autorisées, consommé par {@link DepotAutorisationsDHeuresJpa} seul. */
public interface AutorisationsDHeuresRepository extends JpaRepository<AutorisationDHeuresJpa, UUID> {

    List<AutorisationDHeuresJpa> findByEtablissementAndUsagerIdOrderByValideDuAscInscriteLeAscIdentifiantAsc(
            String etablissement, UUID usager);
}
