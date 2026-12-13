package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.planification.Conflit;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import ca.vinaitsolution.telesoin.domain.planification.Participant;
import ca.vinaitsolution.telesoin.domain.planification.Retrait;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.stereotype.Component;

/**
 * Les participants des occurrences, les avertissements qu'ils ont acceptés et leurs retraits (critères 5.3, 5.11,
 * 5.12; Liquibase 086, 090; ADR-0044, ADR-0229), en ajout seul : un participant, un avertissement ou un retrait ne se
 * réécrit jamais, seuls s'ajoutent ceux que la base n'a pas encore. Pour {@link DepotInterventionsPlanifieesJpa}, dont
 * les transactions sont les siennes.
 */
@Component
class ParticipationsAuxOccurrences {

    private final ParticipantsDesOccurrencesRepository participants;
    private final AvertissementsAcceptesRepository avertissements;
    private final RetraitsDeParticipantsRepository retraits;

    ParticipationsAuxOccurrences(ParticipantsDesOccurrencesRepository participants,
                                 AvertissementsAcceptesRepository avertissements,
                                 RetraitsDeParticipantsRepository retraits) {
        this.participants = participants;
        this.avertissements = avertissements;
        this.retraits = retraits;
    }

    /** Les participants de l'occurrence que la base n'a pas encore, avec leurs avertissements acceptés, à leur rang. */
    void ajouterLesParticipants(OccurrenceDIntervention occurrence) {
        Set<String> presents = participants.findByEtablissementAndOccurrenceInOrderByAssigneAAscIntervenantAsc(
                        occurrence.etablissement().code(), List.of(occurrence.identifiant())).stream()
                .map(ParticipantDOccurrenceJpa::intervenant).collect(Collectors.toSet());
        for (Participant participant : occurrence.participants()) {
            if (presents.contains(participant.intervenant())) {
                continue;
            }
            ParticipantDOccurrenceJpa ligne = participants.save(ParticipantDOccurrenceJpa.de(UUID.randomUUID(),
                    occurrence, participant));
            List<Conflit> acceptes = participant.avertissementsAcceptes();
            avertissements.saveAll(IntStream.range(0, acceptes.size()).mapToObj(rang -> AvertissementAccepteJpa.de(
                    UUID.randomUUID(), ligne, rang + 1, acceptes.get(rang))).toList());
        }
    }

    /** Les retraits de l'occurrence que la base n'a pas encore (Liquibase 090, ADR-0044). */
    void ajouterLesRetraits(OccurrenceDIntervention occurrence) {
        if (occurrence.retraits().isEmpty()) {
            return;
        }
        Set<String> inscrits = retraitsDe(occurrence.etablissement().code(), List.of(occurrence.identifiant()))
                .stream().map(RetraitDeParticipantJpa::intervenant).collect(Collectors.toSet());
        retraits.saveAll(occurrence.retraits().stream().filter(retrait -> !inscrits.contains(retrait.intervenant()))
                .map(retrait -> RetraitDeParticipantJpa.de(UUID.randomUUID(), occurrence, retrait)).toList());
    }

    /** Les participants de ces occurrences, par occurrence, dans l'ordre de leur assignation, avec leurs avertissements. */
    Map<UUID, List<Participant>> participantsDe(String etablissement, Collection<UUID> occurrences) {
        List<ParticipantDOccurrenceJpa> lus = participants
                .findByEtablissementAndOccurrenceInOrderByAssigneAAscIntervenantAsc(etablissement, occurrences);
        Map<UUID, List<Conflit>> acceptes = new HashMap<>();
        if (!lus.isEmpty()) {
            Map<UUID, String> intervenants = lus.stream().collect(Collectors.toMap(
                    ParticipantDOccurrenceJpa::identifiant, ParticipantDOccurrenceJpa::intervenant));
            avertissements.findByEtablissementAndParticipantInOrderByRangAsc(etablissement, intervenants.keySet())
                    .forEach(avertissement -> acceptes.computeIfAbsent(avertissement.participant(),
                            cle -> new ArrayList<>()).add(avertissement.versDomaine(
                            intervenants.get(avertissement.participant()))));
        }
        Map<UUID, List<Participant>> parOccurrence = new HashMap<>();
        lus.forEach(lu -> parOccurrence.computeIfAbsent(lu.occurrence(), cle -> new ArrayList<>())
                .add(lu.versDomaine(acceptes.getOrDefault(lu.identifiant(), List.of()))));
        return parOccurrence;
    }

    /** Les participants remplacés de ces occurrences, par occurrence, dans l'ordre de leur retrait (ADR-0044). */
    Map<UUID, List<Retrait>> retraitsParOccurrence(String etablissement, Collection<UUID> occurrences) {
        Map<UUID, List<Retrait>> parOccurrence = new HashMap<>();
        retraitsDe(etablissement, occurrences).forEach(retrait -> parOccurrence
                .computeIfAbsent(retrait.occurrence(), cle -> new ArrayList<>()).add(retrait.versDomaine()));
        return parOccurrence;
    }

    private List<RetraitDeParticipantJpa> retraitsDe(String etablissement, Collection<UUID> occurrences) {
        return retraits.findByEtablissementAndOccurrenceInOrderByRetireAAscIntervenantAsc(etablissement, occurrences);
    }
}
