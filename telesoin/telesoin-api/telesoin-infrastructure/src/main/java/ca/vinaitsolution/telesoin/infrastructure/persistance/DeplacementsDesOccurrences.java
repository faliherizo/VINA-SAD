package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.planification.Conflit;
import ca.vinaitsolution.telesoin.domain.planification.Deplacement;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;
import org.springframework.stereotype.Component;

/**
 * Les déplacements des occurrences et les conflits qu'ils ont acceptés (critère 5.2; Liquibase 241, ADR-0184;
 * ADR-0229), en ajout seul, pour {@link DepotInterventionsPlanifieesJpa}; les transactions sont les siennes.
 */
@Component
class DeplacementsDesOccurrences {

    private final DeplacementsDesOccurrencesRepository deplacements;
    private final ConflitsAcceptesAuDeplacementRepository conflits;

    DeplacementsDesOccurrences(DeplacementsDesOccurrencesRepository deplacements,
                               ConflitsAcceptesAuDeplacementRepository conflits) {
        this.deplacements = deplacements;
        this.conflits = conflits;
    }

    /** Consigne le déplacement de l'occurrence et les conflits qu'il accepte ou lève, dans l'ordre du contrôle. */
    void consigner(OccurrenceDIntervention deplacee, Deplacement deplacement) {
        DeplacementDOccurrenceJpa ligne = deplacements.save(DeplacementDOccurrenceJpa.de(UUID.randomUUID(), deplacee,
                deplacement));
        List<Conflit> acceptes = deplacement.conflitsAcceptes();
        conflits.saveAll(IntStream.range(0, acceptes.size()).mapToObj(rang -> ConflitAccepteAuDeplacementJpa.de(
                UUID.randomUUID(), ligne, rang + 1, acceptes.get(rang))).toList());
    }

    /** Les déplacements de l'occurrence, du plus ancien au plus récent, avec leurs conflits acceptés. */
    List<Deplacement> de(String etablissement, UUID occurrence) {
        Map<UUID, List<Conflit>> parDeplacement = new HashMap<>();
        conflits.deLOccurrence(etablissement, occurrence).forEach(conflit -> parDeplacement
                .computeIfAbsent(conflit.deplacement(), cle -> new ArrayList<>()).add(conflit.versDomaine()));
        return deplacements.findByEtablissementAndOccurrenceOrderByDeplaceAAscIdentifiantAsc(etablissement, occurrence)
                .stream().map(ligne -> ligne.versDomaine(parDeplacement.getOrDefault(ligne.identifiant(), List.of())))
                .toList();
    }
}
