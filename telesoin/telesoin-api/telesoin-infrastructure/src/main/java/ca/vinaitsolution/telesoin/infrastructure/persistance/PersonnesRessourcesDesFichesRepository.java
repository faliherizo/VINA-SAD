package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des personnes-ressources des fiches d'usagers, consommé par {@link DepotFichesUsagerJpa}. */
public interface PersonnesRessourcesDesFichesRepository
        extends JpaRepository<PersonneRessourceDeLaFicheJpa, RangDansLaFiche> {

    List<PersonneRessourceDeLaFicheJpa> findByEtablissementAndUsagerId(String etablissement, UUID usager);

    List<PersonneRessourceDeLaFicheJpa> findByEtablissementAndUsagerIdInOrderByRangAsc(String etablissement,
                                                                                       Collection<UUID> usagers);
}
