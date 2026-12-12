package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.plan.DepotPlansDIntervention;
import ca.vinaitsolution.telesoin.domain.plan.PlanDIntervention;
import ca.vinaitsolution.telesoin.domain.plan.VersionDuPlan;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des plans d'intervention (critères 4.2 et 4.11, Liquibase 077 et 194; ADR-0030, ADR-0142,
 * ADR-0229). On n'y fait qu'insérer : la base refuse toute réécriture (déclencheurs en ajout seul). Chaque lecture
 * est bornée à l'établissement. Deux révisions concurrentes au même numéro : la seconde est refusée par l'unicité du
 * numéro, et reçoit un refus métier.
 */
@Repository
public class DepotPlansDInterventionJpa implements DepotPlansDIntervention {

    private final PlansDInterventionRepository plans;
    private final VersionsDesPlans versions;
    private final VersionsDesPlansRepository lignesDeVersions;

    public DepotPlansDInterventionJpa(PlansDInterventionRepository plans, VersionsDesPlans versions,
                                      VersionsDesPlansRepository lignesDeVersions) {
        this.plans = plans;
        this.versions = versions;
        this.lignesDeVersions = lignesDeVersions;
    }

    @Override
    @Transactional
    public void ouvrir(PlanDIntervention plan) {
        plans.save(PlanDInterventionJpa.de(plan));
        versions.inserer(plan, plan.premiere());
    }

    @Override
    @Transactional
    public void ajouterVersion(PlanDIntervention plan, VersionDuPlan version) {
        try {
            versions.inserer(plan, version);
        } catch (DataIntegrityViolationException refus) {
            if (!ViolationDUnicite.est(refus)) {
                throw refus;
            }
            throw new RegleMetierViolee("refus.infrastructure.persistance.autre-version-plan-vient-etre-enregistree-relisez",
                    "Une autre version de ce plan vient d'être enregistrée : relisez le plan avant de le réviser.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PlanDIntervention> parIdentifiant(IdentifiantEtablissement etablissement, UUID plan) {
        return reconstituer(etablissement, plans.findByIdentifiantAndEtablissement(plan, etablissement.code())
                .stream().toList()).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PlanDIntervention> deLUsager(IdentifiantEtablissement etablissement, IdentifiantUsager usager) {
        return reconstituer(etablissement, plans.findByEtablissementAndUsagerId(etablissement.code(),
                usager.valeur()));
    }

    /** Les usagers dont la dernière version d'un plan nomme ce compte sur un élément actif (critère 5.12). */
    @Override
    @Transactional(readOnly = true)
    public List<IdentifiantUsager> usagersConfiesA(IdentifiantEtablissement etablissement, String compte) {
        return lignesDeVersions.usagersConfiesA(etablissement.code(), compte).stream().map(IdentifiantUsager::new)
                .toList();
    }

    private List<PlanDIntervention> reconstituer(IdentifiantEtablissement etablissement,
                                                 List<PlanDInterventionJpa> entetes) {
        if (entetes.isEmpty()) {
            return List.of();
        }
        Map<UUID, List<VersionDuPlan>> parPlan = versions.desPlans(etablissement.code(),
                entetes.stream().map(PlanDInterventionJpa::getId).toList());
        return entetes.stream().map(entete -> PlanDIntervention.reconstituer(entete.entete(),
                parPlan.get(entete.getId()))).toList();
    }
}
