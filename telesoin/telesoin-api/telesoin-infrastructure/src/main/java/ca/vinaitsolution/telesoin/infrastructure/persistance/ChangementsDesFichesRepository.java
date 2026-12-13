package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des changements des fiches d'usagers, en ajout seul, consommé par {@link DepotHistoriqueDeLaFicheJpa}. */
public interface ChangementsDesFichesRepository
        extends JpaRepository<ChangementDeLaFicheJpa, ChangementDeLaFicheJpa.Cle> {

    List<ChangementDeLaFicheJpa> findByUsagerIdAndEtablissement(UUID usager, String etablissement);
}
