package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des avis d'affectation et de leur prise de connaissance, consommé par {@link DepotAvisDAffectationJpa}. */
public interface AvisDAffectationRepository extends JpaRepository<AvisDAffectationJpa, UUID> {

    /** Un avis et l'instant où son intervenant en a pris connaissance, s'il l'a fait. */
    record AvisLu(AvisDAffectationJpa avis, Instant prisLe) {
    }

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.AvisDAffectationRepository$AvisLu(a, p.le)
              from AvisDAffectationJpa a left join PriseDeConnaissanceDAvisJpa p on p.avis = a.identifiant
             where a.etablissement = :etablissement and a.intervenant = :intervenant and a.le >= :depuis
             order by a.le desc, a.identifiant
            """)
    List<AvisLu> deLIntervenant(@Param("etablissement") String etablissement,
                                @Param("intervenant") String intervenant, @Param("depuis") Instant depuis);

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.AvisDAffectationRepository$AvisLu(a, p.le)
              from AvisDAffectationJpa a left join PriseDeConnaissanceDAvisJpa p on p.avis = a.identifiant
             where a.etablissement = :etablissement and a.identifiant = :avis
            """)
    List<AvisLu> avis(@Param("etablissement") String etablissement, @Param("avis") UUID avis);

    /**
     * Inscrit la prise de connaissance de l'avis s'il est de cet établissement et qu'elle ne l'est pas déjà, en une
     * seule instruction : une seconde prise de connaissance ne s'inscrit pas.
     */
    @Modifying
    @Query("""
            insert into PriseDeConnaissanceDAvisJpa (avis, etablissement, le)
            select a.identifiant, a.etablissement, :le from AvisDAffectationJpa a
             where a.identifiant = :avis and a.etablissement = :etablissement
               and not exists (select 1 from PriseDeConnaissanceDAvisJpa p where p.avis = a.identifiant)
            """)
    int prendreConnaissance(@Param("etablissement") String etablissement, @Param("avis") UUID avis,
                            @Param("le") Instant le);
}
