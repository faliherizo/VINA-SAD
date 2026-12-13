package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.identite.TentativeSurCompteInconnu;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

/**
 * Dépôt Spring Data du registre des tentatives sur compte inconnu, consommé par
 * {@code infrastructure.journal.RegistreDesTentativesInconnues} seul.
 */
public interface TentativesSurCompteInconnuRepository extends JpaRepository<TentativeSurCompteInconnuJpa, UUID> {

    @Transactional
    @Modifying
    @Query("""
            insert into TentativeSurCompteInconnuJpa (identifiant, survenueA, empreinte, voie)
            values (:identifiant, :survenue, :empreinte, :voie)
            """)
    int consigner(@Param("identifiant") UUID identifiant, @Param("survenue") Instant survenue,
                  @Param("empreinte") String empreinte, @Param("voie") String voie);

    long countBySurvenueABetween(Instant debut, Instant fin);

    /**
     * Les tentatives de la période, chacune avec le nombre de celles de la même période qui portent la même empreinte
     * (index {@code ix_tentative_sur_compte_inconnu_empreinte}); les plus récentes d'abord, puis par identifiant.
     */
    @Query("""
            select new ca.vinaitsolution.telesoin.domain.identite.TentativeSurCompteInconnu(t.identifiant, t.survenueA,
                   t.empreinte, t.voie,
                   (select count(r) from TentativeSurCompteInconnuJpa r
                     where r.empreinte = t.empreinte and r.survenueA between :debut and :fin))
              from TentativeSurCompteInconnuJpa t
             where t.survenueA between :debut and :fin
             order by t.survenueA desc, t.identifiant
            """)
    List<TentativeSurCompteInconnu> pendant(@Param("debut") Instant debut, @Param("fin") Instant fin, Pageable page);
}
