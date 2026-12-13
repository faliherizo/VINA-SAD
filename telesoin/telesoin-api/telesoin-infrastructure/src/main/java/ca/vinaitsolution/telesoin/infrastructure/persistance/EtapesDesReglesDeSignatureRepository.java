package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des étapes des circuits des règles de signature, consommé par {@link DepotReglesDeSignatureJpa}. */
public interface EtapesDesReglesDeSignatureRepository
        extends JpaRepository<EtapeDeRegleDeSignatureJpa, RangDansLeCircuit> {

    List<EtapeDeRegleDeSignatureJpa> findByPorteurInOrderByPorteurAscRangAsc(Collection<UUID> regles);
}
