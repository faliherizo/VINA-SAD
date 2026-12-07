package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.planification.ControleurDesAssignations.Placement;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaContinuite.VueOccurrenceARemplacer;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaContinuite.VueRemplacant;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueAssignation;
import ca.vinaitsolution.telesoin.domain.horaire.DisponibiliteEffective;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.organisation.DepotPortsDAttache;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.planification.Conflit;
import ca.vinaitsolution.telesoin.domain.planification.MotifDeChangement;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import ca.vinaitsolution.telesoin.domain.planification.Participant;
import ca.vinaitsolution.telesoin.domain.planification.ReferentielsDeLaPlanification;
import ca.vinaitsolution.telesoin.domain.planification.Retrait;
import ca.vinaitsolution.telesoin.domain.route.DepotLieux;
import ca.vinaitsolution.telesoin.domain.route.Geocodeur;
import ca.vinaitsolution.telesoin.domain.route.MatriceDeDeplacements;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Remplacer un intervenant sur une intervention planifiée (critères 2.7 et 5.5 du Devis, ADR-0044) : lire
 * les occurrences à venir d'un intervenant absent, proposer des remplaçants de l'équipe passés aux
 * contrôles de l'assignation (critère 5.3), puis remplacer — la décision reste humaine.
 *
 * <p>Le remplacement retire l'intervenant de l'occurrence, ou d'elle et des suivantes de la série, et y
 * assigne le remplaçant sous les mêmes contrôles qu'une assignation : un conflit bloquant refuse le tout,
 * des avertissements passent avec un motif. Le retrait garde le motif du référentiel, son auteur et son
 * instant; l'assignation d'origine reste lisible.
 */
public class RemplacerUnIntervenant {

    static final int JOURS_PAR_DEFAUT = 14;

    private final AccesALaPlanification acces;
    private final ControleurDesAssignations controleur;
    private final Optional<ProximiteDesRemplacants> proximite;

    /**
     * Les moteurs de la proximité des remplaçants (US-598; Devis 6.5; addenda 2, Q11) : le géocodeur et la matrice
     * du moteur de routes (ADR-0062), le cache des lieux, les ports d'attache.
     */
    public record MoteursDeProximite(Geocodeur geocodeur, MatriceDeDeplacements.Calcul matrices, DepotLieux lieux,
                                     DepotPortsDAttache portsDAttache) {
    }

    /** Sans moteurs : les remplaçants se classent par les seuls contrôles de l'assignation. */
    public RemplacerUnIntervenant(SourcesDeLaPlanification sources) {
        this.acces = new AccesALaPlanification(sources);
        this.controleur = new ControleurDesAssignations(acces);
        this.proximite = Optional.empty();
    }

    public RemplacerUnIntervenant(SourcesDeLaPlanification sources, MoteursDeProximite moteurs) {
        this.acces = new AccesALaPlanification(sources);
        this.controleur = new ControleurDesAssignations(acces);
        this.proximite = Optional.of(new ProximiteDesRemplacants(acces, moteurs));
    }

    /**
     * Un remplacement : qui part, qui reçoit, pourquoi; le motif d'acceptation accepte les avertissements
     * du remplaçant, s'il y en a.
     *
     * @param toutesLesOccurrencesAVenir cette occurrence et les suivantes de la série où l'intervenant figure
     * @param derogation                 vrai si la personne demande de lever les conflits bloquants du remplaçant
     *                                   (US-585)
     */
    public record CommandeRemplacement(String sortant, String entrant, UUID motif, String precision,
                                       boolean toutesLesOccurrencesAVenir, String motifDAcceptation,
                                       boolean derogation) {

        /** Un remplacement sans dérogation. */
        public CommandeRemplacement(String sortant, String entrant, UUID motif, String precision,
                                    boolean toutesLesOccurrencesAVenir, String motifDAcceptation) {
            this(sortant, entrant, motif, precision, toutesLesOccurrencesAVenir, motifDAcceptation, false);
        }
    }

    /**
     * Les occurrences prévues et à venir de l'intervenant entre deux jours (quatorze jours par défaut, un
     * trimestre au plus), chacune dite « indisponible » si son horaire ou une absence ne la couvre pas.
     */
    @Journalise(ActeJournalise.CONSULTER_LES_OCCURRENCES_A_REMPLACER)
    public List<VueOccurrenceARemplacer> occurrencesARemplacer(ContexteAutorisation contexte, String intervenant,
                                                               LocalDate du, LocalDate au) {
        AccesALaPlanification.exigerLaContinuite(contexte);
        String vise = acces.intervenantCouvert(contexte, intervenant, AccesALaPlanification.CONTINUITE);
        LocalDate debut = du == null ? acces.aujourdHui(contexte) : du;
        LocalDate fin = au == null ? debut.plusDays(JOURS_PAR_DEFAUT - 1L) : au;
        if (fin.isBefore(debut) || ChronoUnit.DAYS.between(debut, fin) >= ControleurDesAssignations.JOURS_PAR_LECTURE) {
            throw new RegleMetierViolee("refus.application.planification.choisissez-periode-plus-jours-qui-finit-apres",
                    "Choisissez une période d'au plus {{joursParLecture}} jours, qui finit après son début.",
                    ParametreDeRefus.texte("joursParLecture", String.valueOf(ControleurDesAssignations.JOURS_PAR_LECTURE)));
        }
        Instant maintenant = acces.horloge(contexte).instant();
        Intervalle periode = new Intervalle(debut.atStartOfDay(acces.fuseau(contexte)).toInstant(),
                fin.plusDays(1).atStartOfDay(acces.fuseau(contexte)).toInstant());
        List<OccurrenceDIntervention> siennes = acces.sources().interventions()
                .deParticipants(contexte, Set.of(vise), periode).stream()
                .filter(OccurrenceDIntervention::estPrevue)
                .filter(occurrence -> !occurrence.periode().debut().isBefore(maintenant))
                .filter(occurrence -> occurrence.intervenants().contains(vise)).toList();
        DisponibiliteEffective disponibilite = acces.sources().controles().disponibilites()
                .de(contexte, Set.of(vise), debut, fin.plusDays(1)).get(vise);
        LectureDeLAgenda lecture = LectureDeLAgenda.pour(acces, contexte, siennes);
        return siennes.stream().sorted(Comparator.comparing(occurrence -> occurrence.periode().debut()))
                .map(occurrence -> new VueOccurrenceARemplacer(lecture.vue(occurrence),
                        !disponibilite.couvre(occurrence.periode()))).toList();
    }

    /**
     * Les membres de l'équipe de l'occurrence qui pourraient remplacer l'intervenant, chacun avec ce que
     * les contrôles relèvent, son territoire et son temps de trajet (US-598) : les proposables d'abord; parmi eux,
     * ceux du territoire de l'équipe, puis les moins de conflits, puis le trajet le plus court (inconnu en dernier);
     * les bloqués en dernier.
     */
    @Journalise(ActeJournalise.PROPOSER_DES_REMPLACANTS)
    public List<VueRemplacant> remplacants(ContexteAutorisation contexte, String occurrence, String sortant) {
        AccesALaPlanification.exigerLaContinuite(contexte);
        OccurrenceDIntervention trouvee = occurrenceARemplacer(contexte, occurrence, sortant);
        Equipe equipe = acces.equipe(contexte, trouvee.equipe().valeur(), AccesALaPlanification.CONTINUITE);
        Set<String> exclus = new java.util.HashSet<>(trouvee.intervenants());
        trouvee.retraits().forEach(retrait -> exclus.add(retrait.intervenant()));
        List<Placement> placements = equipe.membres().stream().filter(membre -> !exclus.contains(membre)).sorted()
                .map(membre -> Placement.enRemplacement(trouvee, membre, sortant)).toList();
        Map<Placement, List<Conflit>> conflits = controleur.controler(contexte, placements,
                PlanifierLesInterventions.intervention(acces, contexte, trouvee).caracteristiques().competencesRequises());
        LectureDeLAgenda lecture = LectureDeLAgenda.pour(acces, contexte, List.of());
        Map<String, ProximiteDesRemplacants.Proximite> proximites = proximite.map(evaluation -> evaluation.evaluer(
                contexte, trouvee, equipe, PlanifierLesInterventions.intervention(acces, contexte, trouvee)
                        .caracteristiques().lieu(), placements.stream().map(Placement::intervenant).toList()))
                .orElse(Map.of());
        return conflits.entrySet().stream().map(entree -> {
                    ProximiteDesRemplacants.Proximite sienne = proximites.getOrDefault(entree.getKey().intervenant(),
                            ProximiteDesRemplacants.Proximite.INCONNUE);
                    return new VueRemplacant(entree.getKey().intervenant(),
                            entree.getValue().stream().noneMatch(Conflit::estBloquant),
                            entree.getValue().stream().map(lecture::vueConflit).toList(), sienne.memeTerritoire(),
                            sienne.trajetMinutes().isPresent() ? sienne.trajetMinutes().getAsLong() : null);
                })
                .sorted(Comparator.comparing((VueRemplacant vue) -> !vue.proposable())
                        .thenComparing(vue -> !vue.memeTerritoire())
                        .thenComparing(vue -> vue.conflits().size())
                        .thenComparing(VueRemplacant::trajetMinutes, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(VueRemplacant::intervenant))
                .toList();
    }

    @Journalise(ActeJournalise.REMPLACER_UN_INTERVENANT)
    public VueAssignation remplacer(ContexteAutorisation contexte, String occurrence, CommandeRemplacement commande) {
        AccesALaPlanification.exigerLaContinuite(contexte);
        if (commande == null) {
            throw new RegleMetierViolee("refus.application.planification.remplacement-nomme-intervenant-part-celui",
                    "Un remplacement nomme l'intervenant qui part et celui qui le remplace.");
        }
        OccurrenceDIntervention depart = occurrenceARemplacer(contexte, occurrence, commande.sortant());
        String entrant = acces.intervenantCouvert(contexte, commande.entrant(), AccesALaPlanification.CONTINUITE);
        MotifDeChangement motif = MotifDeChangement.de(acces.sources().referentiels().exigerActive(
                contexte.etablissement(), ReferentielsDeLaPlanification.MOTIF_DE_TRANSFERT, commande.motif()).id(),
                commande.precision());
        List<OccurrenceDIntervention> cibles = cibles(contexte, depart, commande);
        Map<Placement, List<Conflit>> conflits = controleur.controler(contexte,
                cibles.stream().map(cible -> Placement.enRemplacement(cible, entrant, commande.sortant())).toList(),
                PlanifierLesInterventions.intervention(acces, contexte, depart).caracteristiques()
                        .competencesRequises());
        List<Conflit> acceptes = AssignerLesIntervenants.trancher(acces, contexte,
                conflits.values().stream().flatMap(List::stream).toList(), AssignerLesIntervenants.acceptation(contexte,
                        commande.motifDAcceptation(), commande.derogation()));
        Instant maintenant = acces.horloge(contexte).instant();
        String par = contexte.identifiantUtilisateur();
        List<OccurrenceDIntervention> remplacees = conflits.entrySet().stream().map(entree -> {
            OccurrenceDIntervention remplacee = entree.getKey().occurrence().remplacer(
                    new Retrait(commande.sortant().strip(), entrant, motif, par, maintenant, Optional.empty()),
                    new Participant(entrant, par, maintenant, commande.motifDAcceptation(), entree.getValue()));
            acces.sources().interventions().enregistrer(remplacee);
            return remplacee;
        }).toList();
        LectureDeLAgenda lecture = LectureDeLAgenda.pour(acces, contexte, remplacees);
        return new VueAssignation(lecture.vues(remplacees), acceptes.stream().map(lecture::vueConflit).toList());
    }

    /** L'occurrence, prévue, d'une équipe couverte, où figure l'intervenant à remplacer. */
    private OccurrenceDIntervention occurrenceARemplacer(ContexteAutorisation contexte, String occurrence,
                                                         String sortant) {
        OccurrenceDIntervention trouvee = PlanifierLesInterventions.occurrence(acces, contexte, occurrence);
        acces.exigerLEquipeCouverte(contexte, trouvee.equipe(), AccesALaPlanification.CONTINUITE);
        if (!trouvee.estPrevue()) {
            throw new RegleMetierViolee("refus.application.planification.seule-occurrence-prevue-ni-annulee-ni-suspendue",
                    "Seule une occurrence prévue — ni annulée, ni suspendue — change d'intervenant.");
        }
        if (sortant == null || !trouvee.intervenants().contains(sortant.strip())) {
            throw new RegleMetierViolee("refus.application.planification.choisissez-intervenant-participe-occurrence",
                    "Choisissez un intervenant qui participe à cette occurrence.");
        }
        return trouvee;
    }

    /** L'occurrence seule, ou elle et les occurrences prévues suivantes de la série où l'intervenant figure. */
    private List<OccurrenceDIntervention> cibles(ContexteAutorisation contexte, OccurrenceDIntervention depart,
                                                 CommandeRemplacement commande) {
        if (!commande.toutesLesOccurrencesAVenir()) {
            return List.of(depart);
        }
        String sortant = commande.sortant().strip();
        return acces.sources().interventions().occurrencesDe(contexte, depart.intervention()).stream()
                .filter(OccurrenceDIntervention::estPrevue)
                .filter(cible -> !cible.periode().debut().isBefore(depart.periode().debut()))
                .filter(cible -> cible.intervenants().contains(sortant))
                .toList();
    }
}
