package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des filtres des vues de rapport, consommé par {@link DepotVuesEnregistreesJpa} seul. */
public interface FiltresDeVuesDeRapportRepository
        extends JpaRepository<FiltreDeVueDeRapportJpa, FiltreDeVueDeRapportJpa.Cle> {

    List<FiltreDeVueDeRapportJpa> findByVueOrderByRangAsc(UUID vue);

    /** Les filtres d'une vue, retirés avant d'être réécrits. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from FiltreDeVueDeRapportJpa f where f.vue = :vue")
    int deleteDeLaVue(@Param("vue") UUID vue);

    /** Les filtres d'une vue de cet établissement, retirés avec elle. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from FiltreDeVueDeRapportJpa f where f.vue = :vue and f.etablissement = :etablissement")
    int deleteDeLaVueDeLEtablissement(@Param("etablissement") String etablissement, @Param("vue") UUID vue);
}
