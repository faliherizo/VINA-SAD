package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des cibles d'indicateurs, consommé par {@link DepotCiblesDIndicateursJpa} seul. */
public interface CiblesDIndicateursRepository extends JpaRepository<CibleDIndicateurJpa, UUID> {

    List<CibleDIndicateurJpa> findByEtablissementOrderByDeclareeLeAscIdentifiantAsc(String etablissement);
}
