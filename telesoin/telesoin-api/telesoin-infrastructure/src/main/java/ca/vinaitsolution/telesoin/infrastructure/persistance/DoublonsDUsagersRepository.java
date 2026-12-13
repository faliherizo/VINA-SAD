package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des doublons d'usagers, consommé par {@link DepotDoublonsDUsagersJpa} seul. */
public interface DoublonsDUsagersRepository extends JpaRepository<DoublonDUsagersJpa, UUID> {

    List<DoublonDUsagersJpa> findByEtablissementAndIdentifiant(String etablissement, UUID identifiant);

    @Query("""
            select d from DoublonDUsagersJpa d
             where d.etablissement = :etablissement
               and (d.conserve = :un and d.verse = :autre or d.conserve = :autre and d.verse = :un)
             order by d.signaleLe
            """)
    List<DoublonDUsagersJpa> entre(@Param("etablissement") String etablissement, @Param("un") UUID un,
                                   @Param("autre") UUID autre);

    @Query("""
            select d from DoublonDUsagersJpa d
             where d.etablissement = :etablissement and (d.conserve = :dossier or d.verse = :dossier)
             order by d.signaleLe, d.identifiant
            """)
    List<DoublonDUsagersJpa> quiNomment(@Param("etablissement") String etablissement, @Param("dossier") UUID dossier);

    /**
     * Les doublons encore à décider, du plus ancien au plus récent : ceux sans décision. Un doublon décidé n'y revient
     * pas — la base ne range que des décisions fusionné, écarté ou annulé (Liquibase 109), jamais « à décider ».
     */
    @Query("""
            select d from DoublonDUsagersJpa d
             where d.etablissement = :etablissement
               and not exists (select 1 from DecisionSurDoublonJpa x where x.doublon = d.identifiant)
             order by d.signaleLe, d.identifiant
            """)
    List<DoublonDUsagersJpa> aDecider(@Param("etablissement") String etablissement, Limit limite);

    @Query("""
            select d from DoublonDUsagersJpa d where d.etablissement = :etablissement
             order by d.signaleLe desc, d.identifiant
            """)
    List<DoublonDUsagersJpa> recents(@Param("etablissement") String etablissement, Limit limite);
}
