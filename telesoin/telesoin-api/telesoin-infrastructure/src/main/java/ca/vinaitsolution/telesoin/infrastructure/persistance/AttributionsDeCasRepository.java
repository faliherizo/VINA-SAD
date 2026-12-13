package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des attributions de cas, consommé par {@link DepotAttributionsDeCasJpa} seul. */
public interface AttributionsDeCasRepository extends JpaRepository<AttributionDeCasJpa, UUID> {

    /** Une attribution et sa fin, s'il y en a une, lues ensemble. */
    record AttributionLue(AttributionDeCasJpa attribution, FinDAttributionDeCasJpa fin) {
    }

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.AttributionsDeCasRepository$AttributionLue(
                   a, f)
              from AttributionDeCasJpa a left join FinDAttributionDeCasJpa f on f.attribution = a.identifiant
             where a.etablissement = :etablissement and a.identifiant = :identifiant
            """)
    List<AttributionLue> parIdentifiant(@Param("etablissement") String etablissement,
                                        @Param("identifiant") UUID identifiant);

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.AttributionsDeCasRepository$AttributionLue(
                   a, f)
              from AttributionDeCasJpa a left join FinDAttributionDeCasJpa f on f.attribution = a.identifiant
             where a.etablissement = :etablissement and a.usagerId = :usager
             order by a.debut, a.attribueeA, a.identifiant
            """)
    List<AttributionLue> deLUsager(@Param("etablissement") String etablissement, @Param("usager") UUID usager);

    /** Les attributions commencées ce jour-là ou avant, sans fin ou finissant après. */
    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.AttributionsDeCasRepository$AttributionLue(
                   a, f)
              from AttributionDeCasJpa a left join FinDAttributionDeCasJpa f on f.attribution = a.identifiant
             where a.etablissement = :etablissement and a.debut <= :jour and (f.fin is null or f.fin > :jour)
             order by a.debut, a.attribueeA, a.identifiant
            """)
    List<AttributionLue> activesLe(@Param("etablissement") String etablissement, @Param("jour") LocalDate jour);
}
