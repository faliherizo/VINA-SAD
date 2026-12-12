package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des corrections de fiches, en ajout seul, consommé par {@link DepotCorrectionsDeFichesJpa}. */
public interface CorrectionsDeFichesRepository extends JpaRepository<CorrectionDeFicheJpa, UUID> {

    List<CorrectionDeFicheJpa> findByEtablissementAndUsagerIdOrderByConsigneeAAscIdentifiantAsc(String etablissement,
                                                                                                UUID usager);
}
