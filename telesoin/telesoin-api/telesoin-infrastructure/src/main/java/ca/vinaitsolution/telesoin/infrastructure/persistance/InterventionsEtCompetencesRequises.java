package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.planification.InterventionPlanifiee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Les interventions planifiées et leurs compétences requises (critères 5.2, 5.3; Liquibase 086; ADR-0229), écrites une
 * fois et relues ensemble, pour {@link DepotInterventionsPlanifieesJpa}; les transactions sont les siennes.
 */
@Component
class InterventionsEtCompetencesRequises {

    private final InterventionsPlanifieesRepository interventions;
    private final CompetencesRequisesRepository competences;

    InterventionsEtCompetencesRequises(InterventionsPlanifieesRepository interventions,
                                       CompetencesRequisesRepository competences) {
        this.interventions = interventions;
        this.competences = competences;
    }

    void inscrire(InterventionPlanifiee intervention) {
        interventions.save(InterventionPlanifieeJpa.de(intervention));
        competences.saveAll(intervention.caracteristiques().competencesRequises().stream()
                .map(competence -> CompetenceRequiseJpa.de(UUID.randomUUID(), intervention, competence)).toList());
    }

    /** Les interventions demandées de cet établissement, par identifiant, avec leurs compétences requises. */
    Map<UUID, InterventionPlanifiee> lire(String etablissement, Collection<UUID> identifiants) {
        Map<UUID, Set<IdentifiantValeur>> requises = new HashMap<>();
        competences.findByEtablissementAndInterventionIn(etablissement, identifiants).forEach(requise -> requises
                .computeIfAbsent(requise.intervention(), cle -> new HashSet<>()).add(requise.competence()));
        Map<UUID, InterventionPlanifiee> lues = new LinkedHashMap<>();
        interventions.findByEtablissementAndIdentifiantIn(etablissement, identifiants).forEach(ligne -> lues.put(
                ligne.identifiant(), ligne.versDomaine(requises.getOrDefault(ligne.identifiant(), Set.of()))));
        return lues;
    }
}
