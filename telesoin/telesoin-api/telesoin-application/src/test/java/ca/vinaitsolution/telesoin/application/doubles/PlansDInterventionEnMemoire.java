package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.plan.DepotPlansDIntervention;
import ca.vinaitsolution.telesoin.domain.plan.PlanDIntervention;
import ca.vinaitsolution.telesoin.domain.plan.VersionDuPlan;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Plans d'intervention en mémoire, fidèles au contrat du dépôt JDBC (Liquibase 077) : en ajout seul,
 * bornés à l'établissement, un numéro de version pris une seule fois. Les plans sont recopiés à la
 * lecture, pour qu'une version ajoutée à l'agrégat sans être enregistrée reste invisible.
 */
public class PlansDInterventionEnMemoire implements DepotPlansDIntervention {

    private final Map<UUID, PlanDIntervention.EnteteDuPlan> entetes = new LinkedHashMap<>();
    private final Map<UUID, List<VersionDuPlan>> versions = new LinkedHashMap<>();

    @Override
    public void ouvrir(PlanDIntervention plan) {
        entetes.put(plan.identifiant(), plan.entete());
        versions.put(plan.identifiant(), new ArrayList<>(List.of(plan.premiere())));
    }

    @Override
    public void ajouterVersion(PlanDIntervention plan, VersionDuPlan version) {
        List<VersionDuPlan> deCePlan = versions.get(plan.identifiant());
        if (deCePlan.stream().anyMatch(existante -> existante.numero() == version.numero())) {
            throw new RegleMetierViolee("Une autre version de ce plan vient d'être enregistrée.");
        }
        deCePlan.add(version);
    }

    @Override
    public Optional<PlanDIntervention> parIdentifiant(IdentifiantEtablissement etablissement, UUID plan) {
        return Optional.ofNullable(entetes.get(plan))
                .filter(entete -> entete.etablissement().equals(etablissement))
                .map(this::relu);
    }

    @Override
    public List<PlanDIntervention> deLUsager(IdentifiantEtablissement etablissement, IdentifiantUsager usager) {
        return entetes.values().stream()
                .filter(entete -> entete.etablissement().equals(etablissement) && entete.usager().equals(usager))
                .map(this::relu)
                .toList();
    }

    @Override
    public List<IdentifiantUsager> usagersConfiesA(IdentifiantEtablissement etablissement, String compte) {
        return entetes.values().stream()
                .filter(entete -> entete.etablissement().equals(etablissement))
                .filter(entete -> relu(entete).estConfieA(compte))
                .map(PlanDIntervention.EnteteDuPlan::usager)
                .distinct()
                .sorted(java.util.Comparator.comparing(IdentifiantUsager::valeur))
                .toList();
    }

    /** Nombre de versions enregistrées pour ce plan. */
    public int nombreDeVersions(UUID plan) {
        return versions.get(plan).size();
    }

    private PlanDIntervention relu(PlanDIntervention.EnteteDuPlan entete) {
        return PlanDIntervention.reconstituer(entete, List.copyOf(versions.get(entete.identifiant())));
    }
}
