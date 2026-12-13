package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des adresses des fiches d'usagers, consommé par {@link DepotFichesUsagerJpa}. */
public interface AdressesDesFichesRepository extends JpaRepository<AdresseDeLaFicheJpa, RangDansLaFiche> {

    List<AdresseDeLaFicheJpa> findByEtablissementAndUsagerId(String etablissement, UUID usager);

    List<AdresseDeLaFicheJpa> findByEtablissementAndUsagerIdInOrderByRangAsc(String etablissement,
                                                                             Collection<UUID> usagers);
}
