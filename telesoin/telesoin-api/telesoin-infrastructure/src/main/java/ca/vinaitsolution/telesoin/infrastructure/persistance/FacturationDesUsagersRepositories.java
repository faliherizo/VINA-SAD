package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Les dépôts Spring Data de la facturation des usagers (US-630, Liquibase 386 / 387), en ajout seul. */
public final class FacturationDesUsagersRepositories {

    private FacturationDesUsagersRepositories() {
    }

    public interface GrillesDePrixRepository extends JpaRepository<GrilleDePrixUsagersJpa, UUID> {

        List<GrilleDePrixUsagersJpa> findByEtablissementOrderByVersionDesc(String etablissement);

        Optional<GrilleDePrixUsagersJpa> findByEtablissementAndVersion(String etablissement, int version);
    }

    public interface PrixDesGrillesRepository extends JpaRepository<PrixDeLaGrilleUsagersJpa, UUID> {

        List<PrixDeLaGrilleUsagersJpa> findByEtablissementAndVersionOrderByItemAscAnneeAsc(String etablissement,
                                                                                         int version);
    }

    public interface TypesDeSuiviRepository extends JpaRepository<TypeDeSuiviDEpisodeJpa, UUID> {

        List<TypeDeSuiviDEpisodeJpa> findByEtablissementAndEpisodeIdOrderByDecideeLeAscIdentifiantAsc(
                String etablissement, UUID episode);

        List<TypeDeSuiviDEpisodeJpa> findByEtablissementAndEpisodeIdInOrderByDecideeLeAscIdentifiantAsc(
                String etablissement, Collection<UUID> episodes);
    }

    public interface RelevesClosRepository extends JpaRepository<ReleveMensuelClosJpa, UUID> {

        Optional<ReleveMensuelClosJpa> findByEtablissementAndMois(String etablissement, String mois);

        /* Les mois s'écrivent AAAA-MM : l'ordre du texte est celui du calendrier. */
        List<ReleveMensuelClosJpa> findByEtablissementAndMoisBetweenOrderByMoisAsc(String etablissement,
                                                                                  String premier, String dernier);
    }

    public interface LignesDesRelevesRepository extends JpaRepository<LigneDeReleveClosJpa, UUID> {

        List<LigneDeReleveClosJpa> findByEtablissementAndMoisOrderByRangAsc(String etablissement, String mois);
    }

    public interface AvoirsRepository extends JpaRepository<AvoirDeFacturationJpa, UUID> {

        List<AvoirDeFacturationJpa> findByEtablissementAndMoisCorrigeOrderByNumeroAsc(String etablissement,
                                                                                     String mois);
    }

    /** Les épisodes d'un établissement ouverts au moins un instant de la période, leurs transitions avec eux. */
    public interface SuivisDeLaPeriodeRepository
            extends org.springframework.data.repository.Repository<EpisodeSuiviJpa, UUID> {

        @Query("""
                select distinct e from EpisodeSuiviJpa e
                where e.etablissement = :etablissement
                  and e.activeA < :fin
                  and (e.clotureA is null or e.clotureA >= :debut)
                order by e.activeA asc
                """)
        List<EpisodeSuiviJpa> ouvertsPendant(@Param("etablissement") String etablissement,
                                             @Param("debut") Instant debut, @Param("fin") Instant fin);
    }
}
