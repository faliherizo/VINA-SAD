package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.charge.ActiviteDeTravail;
import ca.vinaitsolution.telesoin.domain.charge.ActivitesDeTravail;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.planification.DepotInterventionsPlanifiees;
import ca.vinaitsolution.telesoin.domain.planification.InterventionPlanifiee;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import ca.vinaitsolution.telesoin.domain.servicerendu.DepotServicesRendus;
import ca.vinaitsolution.telesoin.domain.servicerendu.Realisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServiceRendu;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Adaptateur du port {@link ActivitesDeTravail} (ADR-0045) : il lit la planification (ADR-0040) et les
 * services rendus (ADR-0043) par leurs propres ports et en livre une copie à la charge de travail, qui ne
 * connaît ni occurrence ni service rendu. Le réalisé est la durée de la version en vigueur, si le service a eu
 * lieu en tout ou en partie; une correction en attente n'y compte pas encore.
 */
@Component
public class ActivitesDeTravailDeLaPlanification implements ActivitesDeTravail {

    private final DepotInterventionsPlanifiees planification;
    private final DepotServicesRendus services;

    public ActivitesDeTravailDeLaPlanification(DepotInterventionsPlanifiees planification, DepotServicesRendus services) {
        this.planification = planification;
        this.services = services;
    }

    @Override
    public List<ActiviteDeTravail> deLEquipe(ContexteAutorisation contexte, IdentifiantEquipe equipe,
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
        Map<UUID, ServiceRendu> rendus = services.desOccurrences(contexte, occurrences.keySet());
        return occurrences.values().stream().filter(une -> interventions.containsKey(une.intervention()))
                .map(une -> copie(une, interventions.get(une.intervention()), Optional.ofNullable(rendus.get(
                        une.identifiant())))).toList();
    }

    private static ActiviteDeTravail copie(OccurrenceDIntervention occurrence, InterventionPlanifiee intervention,
                                           Optional<ServiceRendu> rendu) {
        Optional<Duration> realisee = rendu.map(ServiceRendu::enVigueur)
                .flatMap(version -> version.constat().realisation()).map(Realisation::duree);
        return new ActiviteDeTravail(occurrence.identifiant(), occurrence.equipe(), occurrence.usager(),
                intervention.caracteristiques().mode(), occurrence.jour(), occurrence.periode().duree(),
                !occurrence.estActive(), occurrence.intervenants(), realisee);
    }
}
