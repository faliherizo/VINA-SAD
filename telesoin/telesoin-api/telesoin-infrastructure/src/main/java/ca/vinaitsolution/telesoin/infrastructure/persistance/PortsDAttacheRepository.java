package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des ports d'attache, consommé par {@link DepotPortsDAttacheJpa} seul. */
public interface PortsDAttacheRepository extends JpaRepository<PortDAttacheJpa, PortDAttacheJpa.Cle> {

    /** Une unité et le nombre de ses intervenants : projection calculée par la base, non par les lignes chargées. */
    record EffectifDUnite(String unite, long intervenants) {
    }

    List<PortDAttacheJpa> findByEtablissementOrderByIntervenantAsc(String etablissement);

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.PortsDAttacheRepository$EffectifDUnite(
                p.codePointDeService, count(p))
            from PortDAttacheJpa p where p.etablissement = :etablissement
            group by p.codePointDeService
            """)
    List<EffectifDUnite> effectifsParUnite(@Param("etablissement") String etablissement);
}
