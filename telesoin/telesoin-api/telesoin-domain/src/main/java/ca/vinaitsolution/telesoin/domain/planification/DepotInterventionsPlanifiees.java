package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Port des interventions planifiées et de leurs occurrences (ADR-0040), toujours lues dans l'établissement
 * du contexte. Une intervention ne change plus une fois planifiée; une occurrence se déplace, s'annule une
 * fois, et reçoit des participants — jamais retirés : l'assignation et ses avertissements acceptés sont
 * une trace.
 */
public interface DepotInterventionsPlanifiees {

    /** Enregistre une intervention nouvellement planifiée, avec toutes ses occurrences. */
    void planifier(InterventionPlanifiee intervention, List<OccurrenceDIntervention> occurrences);

    /** Inscrit l'état de l'occurrence : période, annulation, et les participants qui n'y sont pas encore. */
    void enregistrer(OccurrenceDIntervention occurrence);

    /**
     * Inscrit l'occurrence déplacée et, dans la même écriture, son déplacement — périodes, auteur, instant, motif et
     * conflits acceptés avec leur gravité (ADR-0184) —, en ajout seul.
     */
    void deplacer(OccurrenceDIntervention deplacee, Deplacement deplacement);

    Optional<InterventionPlanifiee> intervention(ContexteAutorisation contexte, UUID identifiant);

    /** Les interventions demandées, par identifiant; celles d'un autre établissement n'y sont pas. */
    Map<UUID, InterventionPlanifiee> interventions(ContexteAutorisation contexte, Collection<UUID> identifiants);

    Optional<OccurrenceDIntervention> occurrence(ContexteAutorisation contexte, UUID identifiant);

    /**
     * Les déplacements consignés de l'occurrence, du plus ancien au plus récent, avec leur motif et leurs conflits
     * acceptés (ADR-0184); vide pour une occurrence jamais déplacée ou d'un autre établissement.
     */
    List<Deplacement> deplacementsDe(ContexteAutorisation contexte, UUID occurrence);

    /** Les occurrences d'une intervention, par début croissant. */
    List<OccurrenceDIntervention> occurrencesDe(ContexteAutorisation contexte, UUID intervention);

    /**
     * Les occurrences des interventions planifiées pour cet usager, dans l'établissement du contexte,
     * annulées comprises, dans l'ordre de leur début (chronologie du dossier, ADR-0042).
     */
    List<OccurrenceDIntervention> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager);

    /** Les occurrences, annulées comprises, auxquelles participe l'un de ces intervenants et qui touchent la période. */
    List<OccurrenceDIntervention> deParticipants(ContexteAutorisation contexte, Collection<String> intervenants,
                                                 Intervalle periode);

    /** Les occurrences des interventions de l'équipe qui touchent la période, annulées comprises. */
    List<OccurrenceDIntervention> deLEquipe(ContexteAutorisation contexte, IdentifiantEquipe equipe,
                                            Intervalle periode);
}
