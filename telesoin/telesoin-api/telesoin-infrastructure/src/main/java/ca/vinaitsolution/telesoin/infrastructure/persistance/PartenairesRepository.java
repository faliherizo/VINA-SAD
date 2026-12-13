package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des partenaires inscrits, consommé par {@link DepotPartenairesJpa} seul. */
public interface PartenairesRepository extends JpaRepository<PartenaireJpa, UUID> {

    /**
     * Le partenaire, verrouillé en écriture jusqu'à la fin de la transaction : deux ajouts de version au même
     * partenaire passent l'un après l'autre, et le second voit la version du premier.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from PartenaireJpa p where p.identifiant = :partenaire")
    Optional<PartenaireJpa> verrouiller(@Param("partenaire") UUID partenaire);
}
