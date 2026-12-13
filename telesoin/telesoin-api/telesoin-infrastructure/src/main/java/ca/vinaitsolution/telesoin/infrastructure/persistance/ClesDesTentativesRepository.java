package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Dépôt Spring Data de la clé HMAC des tentatives sur compte inconnu, consommé par
 * {@code infrastructure.journal.RegistreDesTentativesInconnues} seul.
 */
public interface ClesDesTentativesRepository extends JpaRepository<CleDesTentativesJpa, Integer> {

    @Query("select c.cle from CleDesTentativesJpa c where c.rang = 1")
    Optional<String> cle();

    /**
     * Inscrit cette clé si la base n'en a pas encore, dans une transaction à part : une autre instance qui l'a inscrite
     * entre-temps garde la sienne. Si les deux écrivent au même instant, la clé primaire refuse la seconde, dont seule
     * cette transaction-ci est annulée.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    default void tirerSiAbsente(String cle) {
        if (!existsById(CleDesTentativesJpa.RANG)) {
            saveAndFlush(CleDesTentativesJpa.tiree(cle));
        }
    }
}
