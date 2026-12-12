package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des codes des ciblages des types de plan, consommé par {@link DepotCiblagesDesTypesDePlanJpa}. */
public interface CodesDeCiblageRepository extends JpaRepository<CodeDeCiblageJpa, CodeDeCiblageJpa.Cle> {

    List<CodeDeCiblageJpa> findByCiblageIdIn(Collection<UUID> ciblages);
}
