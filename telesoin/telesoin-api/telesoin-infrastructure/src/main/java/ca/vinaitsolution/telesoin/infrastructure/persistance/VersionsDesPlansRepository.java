package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des versions des plans d'intervention, en ajout seul, consommé par {@link VersionsDesPlans}. */
public interface VersionsDesPlansRepository extends JpaRepository<VersionDuPlanJpa, UUID> {

    List<VersionDuPlanJpa> findByEtablissementAndPlanIdInOrderByNumeroAsc(String etablissement, Collection<UUID> plans);

    /** Les usagers dont la dernière version d'un plan nomme ce compte sur un élément actif (critère 5.12). */
    @Query("""
            select distinct v.usagerId from VersionDuPlanJpa v, ElementDuPlanJpa e, ResponsableDuPlanJpa r
             where e.versionId = v.identifiant
               and e.etat = ca.vinaitsolution.telesoin.domain.plan.EtatDeLElement.ACTIF
               and r.versionId = v.identifiant and r.elementCle = e.elementCle
               and r.nature = ca.vinaitsolution.telesoin.domain.plan.Responsable.Nature.INTERVENANT
               and r.reference = :compte and v.etablissement = :etablissement
               and v.numero = (select max(d.numero) from VersionDuPlanJpa d where d.planId = v.planId)
             order by v.usagerId
            """)
    List<UUID> usagersConfiesA(@Param("etablissement") String etablissement, @Param("compte") String compte);
}
