package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des versions des règles par type de prestataire, consommé par {@link DepotReglesDesTypesJpa} seul. */
public interface ReglesDesTypesRepository extends JpaRepository<ReglesDuTypeJpa, ReglesDuTypeJpa.Cle> {

    List<ReglesDuTypeJpa> findByEtablissementAndTypeOrderByVersionDesc(String etablissement, UUID type);

    /** La plus récente version de chaque type réglé de l'établissement, par type. */
    @Query("""
            select r from ReglesDuTypeJpa r
             where r.etablissement = :etablissement and r.version = (
                   select max(d.version) from ReglesDuTypeJpa d
                    where d.etablissement = r.etablissement and d.type = r.type)
             order by r.type
            """)
    List<ReglesDuTypeJpa> enVigueur(@Param("etablissement") String etablissement);
}
