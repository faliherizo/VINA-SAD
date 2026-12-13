package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

/**
 * Échecs du flux analytique partagés entre les instances (critère 11.3, Devis 17.5; ADR-0210), consommés par
 * {@link EchecsDuFluxJpa} seul. Chaque instruction est sa propre transaction : le frein n'exige aucune atomicité entre
 * elles, comme du temps de JDBC.
 */
public interface EchecsDuFluxRepository extends Repository<EchecDuFluxJpa, EchecDuFluxJpa.Cle> {

    @Transactional
    @Modifying
    @Query("insert into EchecDuFluxJpa (cle, survenuA) values (:cle, :moment)")
    int noter(@Param("cle") String cle, @Param("moment") Instant moment);

    @Transactional(readOnly = true)
    @Query("select e.survenuA from EchecDuFluxJpa e where e.cle = :cle and e.survenuA > :limite order by e.survenuA")
    List<Instant> depuis(@Param("cle") String cle, @Param("limite") Instant limite);

    /** Oublie les échecs sortis de la fenêtre du frein, toutes clés confondues. */
    @Transactional
    @Modifying
    @Query("delete from EchecDuFluxJpa e where e.survenuA <= :limite")
    int deleteSortisDeLaFenetre(@Param("limite") Instant limite);

    /** Oublie les échecs d'un compte, après une réussite. */
    @Transactional
    @Modifying
    @Query("delete from EchecDuFluxJpa e where e.cle = :cle")
    int deleteDuCompte(@Param("cle") String cle);
}
