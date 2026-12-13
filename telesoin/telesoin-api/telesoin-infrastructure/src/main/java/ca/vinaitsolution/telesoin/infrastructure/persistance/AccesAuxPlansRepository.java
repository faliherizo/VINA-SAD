package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Dépôt Spring Data des accès des partenaires aux plans, consommé par {@link DepotPlansPartagesJpa} et
 * {@link RetraitsDesPlansPartages}.
 */
public interface AccesAuxPlansRepository extends JpaRepository<AccesAuPlanJpa, UUID> {

    /** Un accès et son retrait, s'il en a un. */
    record AccesLu(AccesAuPlanJpa acces, RetraitDAccesAuPlanJpa retrait) {
    }

    /** L'accès, verrouillé en écriture jusqu'à la fin de la transaction : ses retraits passent un à un. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from AccesAuPlanJpa a where a.etablissement = :etablissement and a.identifiant = :acces")
    Optional<AccesAuPlanJpa> verrouiller(@Param("etablissement") String etablissement, @Param("acces") UUID acces);

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.AccesAuxPlansRepository$AccesLu(a, r)
              from AccesAuPlanJpa a left join RetraitDAccesAuPlanJpa r on r.acces = a.identifiant
             where a.etablissement = :etablissement and a.identifiant = :acces
            """)
    List<AccesLu> acces(@Param("etablissement") String etablissement, @Param("acces") UUID acces);

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.AccesAuxPlansRepository$AccesLu(a, r)
              from AccesAuPlanJpa a left join RetraitDAccesAuPlanJpa r on r.acces = a.identifiant
             where a.etablissement = :etablissement and a.plan = :plan
             order by a.accordeLe, a.identifiant
            """)
    List<AccesLu> duPlan(@Param("etablissement") String etablissement, @Param("plan") UUID plan);

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.AccesAuxPlansRepository$AccesLu(a, r)
              from AccesAuPlanJpa a left join RetraitDAccesAuPlanJpa r on r.acces = a.identifiant
             where a.etablissement = :etablissement and a.partenaire = :partenaire
             order by a.accordeLe, a.identifiant
            """)
    List<AccesLu> duPartenaire(@Param("etablissement") String etablissement, @Param("partenaire") UUID partenaire);

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.AccesAuxPlansRepository$AccesLu(a, r)
              from AccesAuPlanJpa a left join RetraitDAccesAuPlanJpa r on r.acces = a.identifiant
             where a.etablissement = :etablissement and a.usager = :usager
             order by a.accordeLe, a.identifiant
            """)
    List<AccesLu> deLUsager(@Param("etablissement") String etablissement, @Param("usager") UUID usager);
}
