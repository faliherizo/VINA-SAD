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
 * Dépôt Spring Data des partenaires nommés aux plans, consommé par {@link DepotPlansPartagesJpa} et
 * {@link RetraitsDesPlansPartages}.
 */
public interface NominationsAuxPlansRepository extends JpaRepository<PartenaireAuPlanJpa, UUID> {

    /** Une nomination et son retrait, s'il en a un. */
    record NominationLue(PartenaireAuPlanJpa nomination, RetraitDePartenaireAuPlanJpa retrait) {
    }

    /** La nomination, verrouillée en écriture jusqu'à la fin de la transaction : ses retraits passent un à un. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select n from PartenaireAuPlanJpa n where n.etablissement = :etablissement and n.identifiant = :nomination")
    Optional<PartenaireAuPlanJpa> verrouiller(@Param("etablissement") String etablissement,
                                              @Param("nomination") UUID nomination);

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.NominationsAuxPlansRepository$NominationLue(n, r)
              from PartenaireAuPlanJpa n left join RetraitDePartenaireAuPlanJpa r on r.nomination = n.identifiant
             where n.etablissement = :etablissement and n.identifiant = :nomination
            """)
    List<NominationLue> nomination(@Param("etablissement") String etablissement,
                                   @Param("nomination") UUID nomination);

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.NominationsAuxPlansRepository$NominationLue(n, r)
              from PartenaireAuPlanJpa n left join RetraitDePartenaireAuPlanJpa r on r.nomination = n.identifiant
             where n.etablissement = :etablissement and n.plan = :plan
             order by n.nommeLe, n.identifiant
            """)
    List<NominationLue> duPlan(@Param("etablissement") String etablissement, @Param("plan") UUID plan);

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.NominationsAuxPlansRepository$NominationLue(n, r)
              from PartenaireAuPlanJpa n left join RetraitDePartenaireAuPlanJpa r on r.nomination = n.identifiant
             where n.etablissement = :etablissement and n.usager = :usager
             order by n.nommeLe, n.identifiant
            """)
    List<NominationLue> deLUsager(@Param("etablissement") String etablissement, @Param("usager") UUID usager);
}
