package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des transferts de charge, consommé par {@link DepotContinuiteJpa} seul. */
public interface TransfertsDeChargeRepository extends JpaRepository<TransfertDeChargeJpa, UUID> {

    Optional<TransfertDeChargeJpa> findByIdentifiantAndEtablissement(UUID identifiant, String etablissement);

    List<TransfertDeChargeJpa> findByEtablissementOrderByTransfereADescIdentifiantAsc(String etablissement);

    /** Les transferts qui visent cet usager, entiers ou par un de leurs éléments, les plus récents d'abord. */
    @Query("""
            select t from TransfertDeChargeJpa t
             where t.etablissement = :etablissement
               and (t.usagerId = :usager or t.identifiant in (
                    select e.transfert from ElementTransfereJpa e
                     where e.etablissement = :etablissement and e.usagerId = :usager))
             order by t.transfereA desc, t.identifiant
            """)
    List<TransfertDeChargeJpa> deLUsager(@Param("etablissement") String etablissement, @Param("usager") UUID usager);

    /** Les transferts temporaires déjà rendus. */
    @Query("""
            select t.retourDe from TransfertDeChargeJpa t
             where t.etablissement = :etablissement and t.retourDe is not null
            """)
    List<UUID> rendus(@Param("etablissement") String etablissement);
}
