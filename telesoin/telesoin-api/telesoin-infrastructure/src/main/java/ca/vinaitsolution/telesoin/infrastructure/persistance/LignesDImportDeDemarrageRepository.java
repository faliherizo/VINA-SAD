package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des lignes des imports de démarrage, en ajout seul, consommé par {@link DepotRapportsDeDemarrageJpa}. */
public interface LignesDImportDeDemarrageRepository
        extends JpaRepository<LigneDImportDeDemarrageJpa, LigneDImportDeDemarrageJpa.Cle> {

    List<LigneDImportDeDemarrageJpa> findByEtablissementAndImportIdOrderByNumeroAsc(String etablissement,
                                                                                    UUID importId);
}
