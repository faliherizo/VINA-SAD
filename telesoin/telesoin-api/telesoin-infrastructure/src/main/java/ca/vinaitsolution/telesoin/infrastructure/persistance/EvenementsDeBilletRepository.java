package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data de l'historique des demandes de soutien, consommé par {@link BilletterieJpa} seul. */
public interface EvenementsDeBilletRepository extends JpaRepository<EvenementDeBilletJpa, UUID> {

    boolean existsByBilletAndRang(UUID billet, int rang);

    List<EvenementDeBilletJpa> findByBilletInOrderByBilletAscRangAsc(Collection<UUID> billets);
}
