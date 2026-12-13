package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des suspensions de services, consommé par {@link DepotContinuiteJpa} seul. */
public interface SuspensionsDeServicesRepository extends JpaRepository<SuspensionDeServicesJpa, UUID> {

    /** Une suspension et sa reprise, s'il y en a une, lues ensemble. */
    record SuspensionLue(SuspensionDeServicesJpa suspension, RepriseDeServicesJpa reprise) {
    }

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.SuspensionsDeServicesRepository$SuspensionLue(
                   s, r)
              from SuspensionDeServicesJpa s left join RepriseDeServicesJpa r on r.suspension = s.identifiant
             where s.etablissement = :etablissement and s.identifiant = :identifiant
            """)
    List<SuspensionLue> parIdentifiant(@Param("etablissement") String etablissement,
                                       @Param("identifiant") UUID identifiant);

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.SuspensionsDeServicesRepository$SuspensionLue(
                   s, r)
              from SuspensionDeServicesJpa s left join RepriseDeServicesJpa r on r.suspension = s.identifiant
             where s.etablissement = :etablissement and s.usagerId = :usager
             order by s.suspendueA desc, s.identifiant
            """)
    List<SuspensionLue> deLUsager(@Param("etablissement") String etablissement, @Param("usager") UUID usager);
}
