package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.planification.DepotInterventionsPlanifiees;
import ca.vinaitsolution.telesoin.domain.planification.InterventionPlanifiee;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencesPrevues;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Adaptateur du port {@link OccurrencesPrevues} (ADR-0043) : il lit la planification par son propre port
 * (ADR-0040) et en livre une copie au suivi des services rendus, qui ne connaît ni intervention ni
 * occurrence de la planification.
 */
@Component
public class OccurrencesPrevuesDeLaPlanification implements OccurrencesPrevues {

    private final DepotInterventionsPlanifiees planification;

    public OccurrencesPrevuesDeLaPlanification(DepotInterventionsPlanifiees planification) {
        this.planification = planification;
    }

    @Override
    public Optional<OccurrencePrevue> occurrence(ContexteAutorisation contexte, UUID identifiant) {
        return planification.occurrence(contexte, identifiant).flatMap(occurrence -> copier(contexte,
                List.of(occurrence)).stream().findFirst());
    }

    @Override
    public List<OccurrencePrevue> deLEquipe(ContexteAutorisation contexte, IdentifiantEquipe equipe,
                                            Intervalle periode) {
        return copier(contexte, planification.deLEquipe(contexte, equipe, periode));
    }

    private List<OccurrencePrevue> copier(ContexteAutorisation contexte, List<OccurrenceDIntervention> occurrences) {
        Map<UUID, InterventionPlanifiee> interventions = planification.interventions(contexte,
                occurrences.stream().map(OccurrenceDIntervention::intervention).distinct().toList());
        return occurrences.stream().filter(occurrence -> interventions.containsKey(occurrence.intervention()))
                .map(occurrence -> copie(occurrence, interventions.get(occurrence.intervention()))).toList();
    }

    private static OccurrencePrevue copie(OccurrenceDIntervention occurrence, InterventionPlanifiee intervention) {
        return new OccurrencePrevue(occurrence.identifiant(), occurrence.intervention(), occurrence.etablissement(),
                occurrence.equipe(), occurrence.usager(), occurrence.jour(), occurrence.periode(),
                !occurrence.estActive(), occurrence.intervenants(), intervention.caracteristiques().service(),
                intervention.caracteristiques().lieu(), occurrence.periode().duree(),
                intervention.rattachement().demande(), intervention.rattachement().plan());
    }
}
