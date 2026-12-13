package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des versions de plans de routes, consommé par {@link DepotRoutesJpa} seul. */
public interface VersionsDePlansDeRoutesRepository extends JpaRepository<VersionDePlanDeRoutesJpa, UUID> {

    Optional<VersionDePlanDeRoutesJpa> findFirstByEtablissementAndEquipeAndJourOrderByNumeroDesc(String etablissement,
                                                                                                 UUID equipe,
                                                                                                 LocalDate jour);

    /**
     * Les dernières versions de ce jour, chacune la plus récente de son équipe, où l'intervenant a une route : la plus
     * récente d'abord (ADR-0104).
     */
    @Query("""
            select v.identifiant from VersionDePlanDeRoutesJpa v
              join RetourDeRouteJpa r on r.version = v.identifiant and r.intervenant = :intervenant
             where v.etablissement = :etablissement and v.jour = :jour
               and v.numero = (select max(w.numero) from VersionDePlanDeRoutesJpa w
                                where w.etablissement = v.etablissement and w.equipe = v.equipe and w.jour = v.jour)
             order by v.le desc, v.identifiant
            """)
    List<UUID> dernieresOuFigure(@Param("etablissement") String etablissement,
                                 @Param("intervenant") String intervenant, @Param("jour") LocalDate jour,
                                 Limit limite);
}
