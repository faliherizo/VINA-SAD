package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.planification.Deplacement;
import ca.vinaitsolution.telesoin.domain.planification.DepotInterventionsPlanifiees;
import ca.vinaitsolution.telesoin.domain.planification.InterventionPlanifiee;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import ca.vinaitsolution.telesoin.domain.planification.Participant;
import ca.vinaitsolution.telesoin.domain.planification.Retrait;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des interventions planifiées et de leurs occurrences (critères 5.2, 5.3 et 5.8, Liquibase 086;
 * ADR-0229). L'intervention et ses compétences requises s'écrivent une fois; l'occurrence se met à jour (période,
 * annulation, suspension); ses participants et leurs avertissements acceptés s'ajoutent, comme ses retraits, ses
 * déplacements et les conflits qu'ils acceptent (Liquibase 241) — la base, sur PostgreSQL, refuse de les réécrire.
 * Toute lecture est cloisonnée sur l'établissement du contexte.
 */
@Repository
public class DepotInterventionsPlanifieesJpa implements DepotInterventionsPlanifiees {

    private final InterventionsEtCompetencesRequises interventions;
    private final OccurrencesDInterventionRepository occurrences;
    private final ParticipationsAuxOccurrences participations;
    private final DeplacementsDesOccurrences deplacements;

    public DepotInterventionsPlanifieesJpa(InterventionsEtCompetencesRequises interventions,
                                           OccurrencesDInterventionRepository occurrences,
                                           ParticipationsAuxOccurrences participations,
                                           DeplacementsDesOccurrences deplacements) {
        this.interventions = interventions;
        this.occurrences = occurrences;
        this.participations = participations;
        this.deplacements = deplacements;
    }

    @Override
    @Transactional
    public void planifier(InterventionPlanifiee intervention, List<OccurrenceDIntervention> prevues) {
        interventions.inscrire(intervention);
        for (OccurrenceDIntervention occurrence : prevues) {
            occurrences.save(OccurrenceDInterventionJpa.de(occurrence));
            participations.ajouterLesParticipants(occurrence);
        }
    }

    @Override
    @Transactional
    public void enregistrer(OccurrenceDIntervention occurrence) {
        occurrences.findByEtablissementAndIdentifiant(occurrence.etablissement().code(), occurrence.identifiant())
                .ifPresent(ligne -> ligne.appliquer(occurrence));
        participations.ajouterLesParticipants(occurrence);
        participations.ajouterLesRetraits(occurrence);
    }

    @Override
    @Transactional
    public void deplacer(OccurrenceDIntervention deplacee, Deplacement deplacement) {
        enregistrer(deplacee);
        deplacements.consigner(deplacee, deplacement);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<InterventionPlanifiee> intervention(ContexteAutorisation contexte, UUID identifiant) {
        return interventions(contexte, List.of(identifiant)).values().stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, InterventionPlanifiee> interventions(ContexteAutorisation contexte, Collection<UUID> identifiants) {
        if (identifiants.isEmpty()) {
            return Map.of();
        }
        return interventions.lire(contexte.etablissement().code(), identifiants);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<OccurrenceDIntervention> occurrence(ContexteAutorisation contexte, UUID identifiant) {
        return completer(contexte, occurrences.findByEtablissementAndIdentifiant(contexte.etablissement().code(),
                identifiant).stream().toList()).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Deplacement> deplacementsDe(ContexteAutorisation contexte, UUID occurrence) {
        return deplacements.de(contexte.etablissement().code(), occurrence);
    }

    @Override
    @Transactional(readOnly = true)
    public List<OccurrenceDIntervention> occurrencesDe(ContexteAutorisation contexte, UUID intervention) {
        return completer(contexte, occurrences.findByEtablissementAndInterventionOrderByDebutAscIdentifiantAsc(
                contexte.etablissement().code(), intervention));
    }

    @Override
    @Transactional(readOnly = true)
    public List<OccurrenceDIntervention> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return completer(contexte, occurrences.findByEtablissementAndUsagerOrderByDebutAscIdentifiantAsc(
                contexte.etablissement().code(), usager.valeur()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<OccurrenceDIntervention> deParticipants(ContexteAutorisation contexte, Collection<String> intervenants,
                                                        Intervalle periode) {
        if (intervenants.isEmpty()) {
            return List.of();
        }
        return completer(contexte, occurrences.deParticipants(contexte.etablissement().code(), intervenants,
                periode.debut(), periode.fin()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<OccurrenceDIntervention> deLEquipe(ContexteAutorisation contexte, IdentifiantEquipe equipe,
                                                   Intervalle periode) {
        return completer(contexte, occurrences.deLEquipe(contexte.etablissement().code(), equipe.valeur(),
                periode.debut(), periode.fin()));
    }

    /** Les occurrences lues, avec leurs participants, leurs avertissements et leurs retraits, en trois requêtes de plus. */
    private List<OccurrenceDIntervention> completer(ContexteAutorisation contexte,
                                                    List<OccurrenceDInterventionJpa> lues) {
        if (lues.isEmpty()) {
            return List.of();
        }
        String etablissement = contexte.etablissement().code();
        List<UUID> identifiants = lues.stream().map(OccurrenceDInterventionJpa::identifiant).toList();
        Map<UUID, List<Participant>> participants = participations.participantsDe(etablissement, identifiants);
        Map<UUID, List<Retrait>> retraits = participations.retraitsParOccurrence(etablissement, identifiants);
        return lues.stream().map(lue -> lue.versDomaine(participants.getOrDefault(lue.identifiant(), List.of()),
                retraits.getOrDefault(lue.identifiant(), List.of()))).toList();
    }
}
