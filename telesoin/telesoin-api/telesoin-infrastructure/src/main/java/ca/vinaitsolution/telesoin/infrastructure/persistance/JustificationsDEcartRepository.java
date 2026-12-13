package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des motifs d'écart de route, consommé par {@link DepotJustificationsDEcartJpa} seul. */
public interface JustificationsDEcartRepository extends JpaRepository<JustificationDEcartJpa, UUID> {

    List<JustificationDEcartJpa> findByEtablissementAndOccurrenceInOrderByLeAscIdentifiantAsc(String etablissement,
                                                                                              Collection<UUID> occurrences);
}
