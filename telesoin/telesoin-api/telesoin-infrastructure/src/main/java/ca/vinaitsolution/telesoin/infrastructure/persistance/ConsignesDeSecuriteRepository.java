package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des consignes de sécurité, consommé par {@link DepotConsignesDeSecuriteJpa}. */
public interface ConsignesDeSecuriteRepository extends JpaRepository<ConsigneDeSecuriteJpa, UUID> {

    Optional<ConsigneDeSecuriteJpa> findByIdentifiantAndEtablissement(UUID identifiant, String etablissement);

    Optional<ConsigneDeSecuriteJpa> findByIdentifiantAndEtablissementAndUsagerId(UUID identifiant,
                                                                                String etablissement, UUID usager);

    List<ConsigneDeSecuriteJpa> findByEtablissementAndUsagerIdOrderByConsigneeADescIdentifiantAsc(
            String etablissement, UUID usager);

    /** Les consignes non retirées de ces usagers, valides ce jour-là. */
    @Query("""
            select c from ConsigneDeSecuriteJpa c
            where c.etablissement = :etablissement and c.usagerId in :usagers and c.retireeA is null
              and c.debut <= :jour and (c.fin is null or c.fin >= :jour)
            order by c.usagerId, c.debut desc, c.identifiant
            """)
    List<ConsigneDeSecuriteJpa> enVigueur(@Param("etablissement") String etablissement,
                                          @Param("usagers") Collection<UUID> usagers, @Param("jour") LocalDate jour);
}
