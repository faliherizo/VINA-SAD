package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des retours des routes, consommé par {@link RoutesDesVersions} seul. */
public interface RetoursDeRoutesRepository extends JpaRepository<RetourDeRouteJpa, RetourDeRouteJpa.Cle> {

    /**
     * Le retour d'une route et la reprise qui l'a examinée, s'il y en a une : seule une reprise réussie porte un tracé
     * (ADR-0144).
     */
    record RetourLu(RetourDeRouteJpa retour, TraceReconstitueeJpa reconstitue) {
    }

    /** Une route restée sans tracé, avec l'équipe et le jour de sa version. */
    record RetourSansTrace(RetourDeRouteJpa retour, VersionDePlanDeRoutesJpa version) {
    }

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.RetoursDeRoutesRepository$RetourLu(r, t)
              from RetourDeRouteJpa r
              left join TraceReconstitueeJpa t on t.version = r.version and t.intervenant = r.intervenant
             where r.version = :version
             order by r.intervenant
            """)
    List<RetourLu> deLaVersion(@Param("version") UUID version);

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.RetoursDeRoutesRepository$RetourLu(r, t)
              from RetourDeRouteJpa r
              left join TraceReconstitueeJpa t on t.version = r.version and t.intervenant = r.intervenant
             where r.version = :version and r.intervenant = :intervenant
            """)
    List<RetourLu> deLIntervenant(@Param("version") UUID version, @Param("intervenant") String intervenant);

    /** Les routes de l'établissement sans tracé et jamais reprises, des plus anciennes aux plus récentes (ADR-0144). */
    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.RetoursDeRoutesRepository$RetourSansTrace(
                   r, v)
              from RetourDeRouteJpa r join VersionDePlanDeRoutesJpa v on v.identifiant = r.version
             where r.etablissement = :etablissement and r.trace is null
               and not exists (select 1 from TraceReconstitueeJpa t
                                where t.version = r.version and t.intervenant = r.intervenant)
             order by v.jour, v.le, r.version, r.intervenant
            """)
    List<RetourSansTrace> sansTrace(@Param("etablissement") String etablissement, Limit lot);
}
