package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des transitions des cycles de vie publiés, consommé par {@link DepotCyclesDeVieJpa} seul. */
public interface TransitionsDeCyclesDeVieRepository
        extends JpaRepository<TransitionDeCycleDeVieJpa, RangDansLaVersionDuCycle> {

    List<TransitionDeCycleDeVieJpa> findByVersionInOrderByVersionAscRangAsc(Collection<UUID> versions);
}
