package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.planification.ControleurDesAssignations.Placement;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueAssignation;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueDeplacement;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.planification.AcceptationDesConflits;
import ca.vinaitsolution.telesoin.domain.planification.AssignationEnConflit;
import ca.vinaitsolution.telesoin.domain.planification.Conflit;
import ca.vinaitsolution.telesoin.domain.planification.ControleDeLAssignation;
import ca.vinaitsolution.telesoin.domain.planification.Deplacement;
import ca.vinaitsolution.telesoin.domain.planification.InterventionPlanifiee;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import ca.vinaitsolution.telesoin.domain.planification.Participant;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Assigner un ou plusieurs intervenants à une occurrence, ou à toutes les occurrences à venir de la série;
 * déplacer une occurrence (critères 5.3 et 5.8 du Devis, ADR-0040).
 *
 * <p>Chaque placement passe les contrôles du critère 5.3 : chevauchement, indisponibilité, compétence et
 * permission. Un conflit bloquant refuse le tout; des avertissements le laissent passer avec un motif,
 * consigné sur chaque participant avec les avertissements qu'il lève. Rien n'est écrit tant que la
 * décision n'est pas prise pour toutes les occurrences : une série n'est jamais à moitié assignée.
 *
 * <p>Déplacer une occurrence refait les contrôles pour ses participants, sous la même règle; le déplacement se
 * consigne avec les conflits qu'il accepte, leur gravité et leur motif (ADR-0184), que le journal ne reçoit pas.
 *
 * <p>Un conflit bloquant se lève par une dérogation (US-585, ADR-0184) : demandée dans la commande, permise par
 * {@code planification.conflits.deroger}, motivée; elle est consignée sur le participant avec sa gravité, et
 * l'entrée de journal de l'acte nomme les conflits levés.
 */
public class AssignerLesIntervenants {

    private final AccesALaPlanification acces;
    private final ControleurDesAssignations controleur;

    public AssignerLesIntervenants(SourcesDeLaPlanification sources) {
        this.acces = new AccesALaPlanification(sources);
        this.controleur = new ControleurDesAssignations(acces);
    }

    /**
     * Les intervenants à assigner; le motif accepte les avertissements, s'il y en a.
     *
     * @param toutesLesOccurrencesAVenir cette occurrence et les suivantes de la série, plutôt qu'elle seule
     */
    public record CommandeAssignation(List<String> intervenants, boolean toutesLesOccurrencesAVenir,
                                      String motifDAcceptation, boolean derogation) {

        /** Une assignation sans dérogation : un conflit bloquant la refuse. */
        public CommandeAssignation(List<String> intervenants, boolean toutesLesOccurrencesAVenir,
                                   String motifDAcceptation) {
            this(intervenants, toutesLesOccurrencesAVenir, motifDAcceptation, false);
        }
    }

    /**
     * Un nouveau début en heure locale de l'établissement; la durée ne change pas.
     *
     * @param derogation vrai si la personne demande de lever les conflits bloquants (US-585)
     */
    public record CommandeDeplacement(LocalDateTime debut, String motifDAcceptation, boolean derogation) {

        /** Un déplacement sans dérogation. */
        public CommandeDeplacement(LocalDateTime debut, String motifDAcceptation) {
            this(debut, motifDAcceptation, false);
        }
    }

    @Journalise(ActeJournalise.ASSIGNER_UNE_INTERVENTION)
    public VueAssignation assigner(ContexteAutorisation contexte, String occurrence, CommandeAssignation commande) {
        AccesALaPlanification.exigerLaPlanification(contexte);
        OccurrenceDIntervention depart = PlanifierLesInterventions.occurrence(acces, contexte, occurrence);
        acces.exigerLEquipeCouverte(contexte, depart.equipe(), AccesALaPlanification.PLANIFIER);
        if (!depart.estActive()) {
            throw new RegleMetierViolee("refus.application.planification.occurrence-annulee-recoit-plus-personne",
                    "Cette occurrence est annulée : elle ne reçoit plus personne.");
        }
        Set<String> intervenants = intervenants(contexte, commande);
        List<Placement> placements = new ArrayList<>();
        for (OccurrenceDIntervention cible : cibles(contexte, depart, commande.toutesLesOccurrencesAVenir())) {
            intervenants.stream().filter(intervenant -> !cible.intervenants().contains(intervenant))
                    .forEach(intervenant -> placements.add(new Placement(cible, intervenant)));
        }
        if (placements.isEmpty()) {
            throw new RegleMetierViolee("refus.application.planification.intervenants-participent-deja-occurrences",
                    "Ces intervenants participent déjà à ces occurrences.");
        }
        InterventionPlanifiee intervention = intervention(contexte, depart);
        Map<Placement, List<Conflit>> conflits = controleur.controler(contexte, placements,
                intervention.caracteristiques().competencesRequises());
        List<Conflit> acceptes = trancher(contexte, conflits.values().stream().flatMap(List::stream).toList(),
                acceptation(contexte, commande.motifDAcceptation(), commande.derogation()));
        List<OccurrenceDIntervention> assignees = enregistrer(contexte, conflits, commande.motifDAcceptation());
        LectureDeLAgenda lecture = LectureDeLAgenda.pour(acces, contexte, assignees);
        return new VueAssignation(lecture.vues(assignees), acceptes.stream().map(lecture::vueConflit).toList());
    }

    @Journalise(ActeJournalise.DEPLACER_UNE_OCCURRENCE)
    public VueDeplacement deplacer(ContexteAutorisation contexte, String occurrence, CommandeDeplacement commande) {
        AccesALaPlanification.exigerLaPlanification(contexte);
        OccurrenceDIntervention trouvee = PlanifierLesInterventions.occurrence(acces, contexte, occurrence);
        acces.exigerLEquipeCouverte(contexte, trouvee.equipe(), AccesALaPlanification.PLANIFIER);
        if (commande == null || commande.debut() == null) {
            throw new RegleMetierViolee("refus.application.planification.deplacement-donne-nouveau-debut-occurrence",
                    "Un déplacement donne le nouveau début de l'occurrence.");
        }
        Instant debut = commande.debut().atZone(acces.fuseau(contexte)).toInstant();
        OccurrenceDIntervention deplacee = trouvee.deplacer(new Intervalle(debut,
                debut.plus(trouvee.periode().duree())), acces.fuseau(contexte), acces.horloge(contexte).instant());
        List<Conflit> acceptes = trancher(contexte, conflitsDesParticipants(contexte, deplacee),
                acceptation(contexte, commande.motifDAcceptation(), commande.derogation()));
        acces.sources().interventions().deplacer(deplacee, new Deplacement(trouvee.periode(), deplacee.periode(),
                contexte.identifiantUtilisateur(), acces.horloge(contexte).instant(), commande.motifDAcceptation(),
                acceptes));
        LectureDeLAgenda lecture = LectureDeLAgenda.pour(acces, contexte, List.of(deplacee));
        return new VueDeplacement(lecture.vue(deplacee), acceptes.stream().map(lecture::vueConflit).toList());
    }

    /** Les conflits que rencontrent, à la nouvelle période, les participants d'une occurrence déplacée. */
    private List<Conflit> conflitsDesParticipants(ContexteAutorisation contexte, OccurrenceDIntervention deplacee) {
        List<Placement> placements = deplacee.intervenants().stream().sorted()
                .map(intervenant -> new Placement(deplacee, intervenant)).toList();
        return controleur.controler(contexte, placements,
                intervention(contexte, deplacee).caracteristiques().competencesRequises())
                .values().stream().flatMap(List::stream).toList();
    }

    /** Le motif, et la dérogation si elle est demandée : la permission de déroger se lit ici, jamais à l'écran. */
    private static AcceptationDesConflits acceptation(ContexteAutorisation contexte, String motif, boolean derogation) {
        return new AcceptationDesConflits(motif, derogation, AccesALaPlanification.peutDeroger(contexte));
    }

    private List<Conflit> trancher(ContexteAutorisation contexte, List<Conflit> conflits,
                                   AcceptationDesConflits acceptation) {
        return trancher(acces, contexte, conflits, acceptation);
    }

    /** La décision du domaine, sans dérogation (remplacement, transfert, routes). */
    static List<Conflit> trancher(AccesALaPlanification acces, ContexteAutorisation contexte, List<Conflit> conflits,
                                  String motif) {
        return trancher(acces, contexte, conflits, AcceptationDesConflits.motif(motif));
    }

    /**
     * La décision du domaine; un refus repart avec ses conflits dits en toutes lettres, et dit si la personne
     * pourrait y déroger (US-585).
     */
    static List<Conflit> trancher(AccesALaPlanification acces, ContexteAutorisation contexte, List<Conflit> conflits,
                                  AcceptationDesConflits acceptation) {
        try {
            return ControleDeLAssignation.trancherSelon(conflits, acceptation);
        } catch (AssignationEnConflit refus) {
            LectureDeLAgenda lecture = LectureDeLAgenda.pour(acces, contexte, List.of());
            throw new AssignationRefusee(refus.getMessage(), refus.conflits().stream().map(lecture::vueConflit)
                    .toList(), refus.estBloquee(), refus.estDerogeable());
        }
    }

    private Set<String> intervenants(ContexteAutorisation contexte, CommandeAssignation commande) {
        if (commande == null || commande.intervenants() == null || commande.intervenants().isEmpty()) {
            throw new RegleMetierViolee("refus.application.planification.choisissez-moins-intervenant-assigner",
                    "Choisissez au moins un intervenant à assigner.");
        }
        Set<String> intervenants = new LinkedHashSet<>();
        for (String intervenant : commande.intervenants()) {
            intervenants.add(acces.intervenantCouvert(contexte, intervenant, AccesALaPlanification.PLANIFIER));
        }
        return intervenants;
    }

    /** L'occurrence seule, ou elle et les occurrences actives qui la suivent dans la série. */
    private List<OccurrenceDIntervention> cibles(ContexteAutorisation contexte, OccurrenceDIntervention depart,
                                                 boolean toutesAVenir) {
        if (!toutesAVenir) {
            return List.of(depart);
        }
        return acces.sources().interventions().occurrencesDe(contexte, depart.intervention()).stream()
                .filter(OccurrenceDIntervention::estPrevue)
                .filter(cible -> !cible.periode().debut().isBefore(depart.periode().debut()))
                .toList();
    }

    private InterventionPlanifiee intervention(ContexteAutorisation contexte, OccurrenceDIntervention occurrence) {
        return PlanifierLesInterventions.intervention(acces, contexte, occurrence);
    }

    /** Chaque participant porte les avertissements qu'il lève, et le motif qui les accepte. */
    private List<OccurrenceDIntervention> enregistrer(ContexteAutorisation contexte,
                                                      Map<Placement, List<Conflit>> conflits, String motif) {
        Instant maintenant = acces.horloge(contexte).instant();
        Map<java.util.UUID, OccurrenceDIntervention> parOccurrence = new java.util.LinkedHashMap<>();
        conflits.forEach((placement, siens) -> {
            OccurrenceDIntervention courante = parOccurrence.getOrDefault(placement.occurrence().identifiant(),
                    placement.occurrence());
            parOccurrence.put(courante.identifiant(), courante.accueillir(List.of(new Participant(
                    placement.intervenant(), contexte.identifiantUtilisateur(), maintenant, motif, siens))));
        });
        parOccurrence.values().forEach(acces.sources().interventions()::enregistrer);
        return List.copyOf(parOccurrence.values());
    }
}
