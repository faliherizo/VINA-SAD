package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des ciblages des types de plan, en ajout seul, consommé par {@link DepotCiblagesDesTypesDePlanJpa}. */
public interface CiblagesDesTypesDePlanRepository extends JpaRepository<CiblageDuTypeDePlanJpa, UUID> {

    /** La définition la plus récente de chaque type de plan de l'établissement, les plus anciennes d'abord. */
    @Query("""
            select c from CiblageDuTypeDePlanJpa c
             where c.etablissement = :etablissement
               and not exists (select 1 from CiblageDuTypeDePlanJpa plusRecent
                                where plusRecent.etablissement = c.etablissement
                                  and plusRecent.typeValeurId = c.typeValeurId and plusRecent.definiA > c.definiA)
             order by c.definiA, c.identifiant
            """)
    List<CiblageDuTypeDePlanJpa> enVigueur(@Param("etablissement") String etablissement);
}
