package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des états des cycles de vie publiés, consommé par {@link DepotCyclesDeVieJpa} seul. */
public interface EtatsDeCyclesDeVieRepository extends JpaRepository<EtatDeCycleDeVieJpa, RangDansLaVersionDuCycle> {

    List<EtatDeCycleDeVieJpa> findByVersionInOrderByVersionAscRangAsc(Collection<UUID> versions);
}
