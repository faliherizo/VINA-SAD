package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.planification.DepotInterventionsPlanifiees;
import ca.vinaitsolution.telesoin.domain.planification.InterventionPlanifiee;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import ca.vinaitsolution.telesoin.domain.servicerendu.InterventionASuivre;
import ca.vinaitsolution.telesoin.domain.servicerendu.InterventionsASuivre;
import ca.vinaitsolution.telesoin.domain.servicerendu.SituationALaPlanification;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Adaptateur du port {@link InterventionsASuivre} (ADR-0051) : il lit la planification (ADR-0040, ADR-0044) par
 * son propre port et en livre une copie au suivi des interventions, qui ne connaît ni occurrence ni série. Comme
 * pour la charge de travail (ADR-0045), l'équipe voit ses occurrences, assignées ou non, et celles où l'un de ses
 * membres est assigné.
 */
@Component
public class InterventionsASuivreDeLaPlanification implements InterventionsASuivre {

    private final DepotInterventionsPlanifiees planification;

    public InterventionsASuivreDeLaPlanification(DepotInterventionsPlanifiees planification) {
        this.planification = planification;
    }

    @Override
    public List<InterventionASuivre> deLEquipe(ContexteAutorisation contexte, IdentifiantEquipe equipe,
                                               Set<String> membres, Intervalle periode) {
        Map<UUID, OccurrenceDIntervention> occurrences = new LinkedHashMap<>();
        planification.deLEquipe(contexte, equipe, periode).forEach(une -> occurrences.put(une.identifiant(), une));
        if (!membres.isEmpty()) {
            planification.deParticipants(contexte, membres, periode)
                    .forEach(une -> occurrences.putIfAbsent(une.identifiant(), une));
        }
        if (occurrences.isEmpty()) {
            return List.of();
        }
        Map<UUID, InterventionPlanifiee> interventions = planification.interventions(contexte,
                occurrences.values().stream().map(OccurrenceDIntervention::intervention).distinct().toList());
        return occurrences.values().stream().filter(une -> interventions.containsKey(une.intervention()))
                .map(une -> copie(une, interventions.get(une.intervention()))).toList();
    }

    private static InterventionASuivre copie(OccurrenceDIntervention occurrence, InterventionPlanifiee intervention) {
        return new InterventionASuivre(occurrence.identifiant(), occurrence.equipe(), occurrence.usager(),
                intervention.caracteristiques().mode(), intervention.caracteristiques().service(), occurrence.jour(),
                occurrence.periode(), situation(occurrence), occurrence.deplacee(), occurrence.intervenants());
    }

    private static SituationALaPlanification situation(OccurrenceDIntervention occurrence) {
        if (!occurrence.estActive()) {
            return SituationALaPlanification.ANNULEE;
        }
        return occurrence.estSuspendue() ? SituationALaPlanification.SUSPENDUE : SituationALaPlanification.PREVUE;
    }
}
