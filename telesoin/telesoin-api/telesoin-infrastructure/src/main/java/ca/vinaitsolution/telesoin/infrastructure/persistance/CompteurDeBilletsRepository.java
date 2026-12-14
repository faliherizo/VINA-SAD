package ca.vinaitsolution.telesoin.infrastructure.persistance;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Le compteur des numéros de référence des demandes de soutien, en JPQL (ADR-0105, ADR-0267), consommé par
 * {@link ReservationDesNumerosDeBillets} seul, qui tient la transaction de la réservation
 * ({@link IncrementSousConcurrence}).
 */
public interface CompteurDeBilletsRepository extends Repository<CompteurDeBilletsJpa, Integer> {

    /**
     * Avance le compteur de l'année s'il existe, sous le verrou de sa ligne jusqu'à la fin de la transaction.
     *
     * @return 1 si l'année avait déjà un compteur, 0 sinon
     */
    @Modifying
    @Query("update CompteurDeBilletsJpa c set c.dernier = c.dernier + 1 where c.annee = :annee")
    int avancer(@Param("annee") int annee);

    @Query("select c.dernier from CompteurDeBilletsJpa c where c.annee = :annee")
    int dernier(@Param("annee") int annee);

    /**
     * Ouvre l'année à son premier numéro, sauf si une réservation simultanée vient de l'ouvrir.
     *
     * @return 1 si elle est ouverte ici, 0 sinon
     */
    @Modifying
    @Query("insert into CompteurDeBilletsJpa (annee, dernier) values (:annee, 1) on conflict do nothing")
    int ouvrir(@Param("annee") int annee);
}
