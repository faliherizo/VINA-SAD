package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Dépôt Spring Data de la vue étroite des plans d'intervention, consommé par {@link AutorisationsDesServicesJpa} et
 * {@link RattachementsDeLUsagerJpa} : ils vérifient un plan cité, sans le lire.
 */
public interface PlansCitesRepository extends JpaRepository<PlanDInterventionCiteJpa, UUID> {

    /** Le nombre de versions du plan en vigueur au jour dit, et le service de sa demande s'il en a une. */
    record VigueurEtService(long versionsEnVigueur, UUID service) {
    }

    boolean existsByIdentifiantAndEtablissementAndUsagerId(UUID identifiant, String etablissement, UUID usager);

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.PlansCitesRepository$VigueurEtService(
                (select count(v) from EntreeEnVigueurDePlanJpa v
                  where v.planId = p.identifiant and v.enVigueurLe <= :jour), d.serviceValeurId)
            from PlanDInterventionCiteJpa p
            left join DemandeDeServiceJpa d on d.identifiant = p.demandeServiceId and d.etablissement = p.etablissement
            where p.identifiant = :identifiant and p.etablissement = :etablissement
            """)
    Optional<VigueurEtService> vigueurEtService(@Param("identifiant") UUID identifiant,
                                                @Param("etablissement") String etablissement,
                                                @Param("jour") LocalDate jour);
}
