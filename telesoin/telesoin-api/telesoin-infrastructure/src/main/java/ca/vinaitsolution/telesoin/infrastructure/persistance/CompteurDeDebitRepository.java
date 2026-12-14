package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.time.Instant;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

/**
 * Le compteur de quotas partagé, en JPQL (ADR-0049, ADR-0267), consommé par {@link CompteurParFenetreJpa} seul, qui
 * tient la transaction de l'incrément : l'incrément, la lecture et la création d'une fenêtre s'y suivent
 * ({@link IncrementSousConcurrence}).
 */
public interface CompteurDeDebitRepository extends Repository<CompteurDeDebitJpa, CompteurDeDebitJpa.Cle> {

    /**
     * Incrémente la fenêtre si elle existe, sous le verrou de sa ligne jusqu'à la fin de la transaction.
     *
     * @return 1 si la fenêtre existait, 0 sinon
     */
    @Modifying
    @Query("""
            update CompteurDeDebitJpa c set c.nombre = c.nombre + 1
             where c.cle = :cle and c.debutFenetre = :debut
            """)
    int incrementer(@Param("cle") String cle, @Param("debut") Instant debut);

    @Query("select c.nombre from CompteurDeDebitJpa c where c.cle = :cle and c.debutFenetre = :debut")
    long nombre(@Param("cle") String cle, @Param("debut") Instant debut);

    /**
     * Ouvre la fenêtre à sa première requête, sauf si une instance simultanée vient de l'ouvrir.
     *
     * @return 1 si elle est ouverte ici, 0 sinon
     */
    @Modifying
    @Query("""
            insert into CompteurDeDebitJpa (cle, debutFenetre, finFenetre, nombre)
            values (:cle, :debut, :fin, 1)
            on conflict do nothing
            """)
    int ouvrir(@Param("cle") String cle, @Param("debut") Instant debut, @Param("fin") Instant fin);

    /** Oublie les fenêtres finies au plus tard à cet instant, toutes clés confondues. */
    @Transactional
    @Modifying
    @Query("delete from CompteurDeDebitJpa c where c.finFenetre <= :avant")
    int deleteFenetresCloses(@Param("avant") Instant avant);
}
