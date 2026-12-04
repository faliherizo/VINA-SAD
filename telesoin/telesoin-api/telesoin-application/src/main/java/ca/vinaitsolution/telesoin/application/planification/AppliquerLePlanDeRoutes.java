package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.application.journal.PrecisionAuJournal;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.notification.EmettreDesNotifications;
import ca.vinaitsolution.telesoin.application.planification.ControleurDesAssignations.Placement;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueConflit;
import ca.vinaitsolution.telesoin.domain.continuite.TransactionUnique;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.notification.SujetDeNotification;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.planification.Conflit;
import ca.vinaitsolution.telesoin.domain.planification.MotifDeChangement;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import ca.vinaitsolution.telesoin.domain.planification.Participant;
import ca.vinaitsolution.telesoin.domain.planification.ReferentielsDeLaPlanification;
import ca.vinaitsolution.telesoin.domain.planification.Retrait;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.route.ApplicationDuPlan;
import ca.vinaitsolution.telesoin.domain.route.ApplicationDuPlan.Changement;
import ca.vinaitsolution.telesoin.domain.route.ApplicationDuPlan.EtatDeLOccurrence;
import ca.vinaitsolution.telesoin.domain.route.AvisDAffectation;
import ca.vinaitsolution.telesoin.domain.route.DepotAvisDAffectation;
import ca.vinaitsolution.telesoin.domain.route.DepotRoutes;
import ca.vinaitsolution.telesoin.domain.route.PlanDeRoutes;
import ca.vinaitsolution.telesoin.domain.route.VersionDePlan;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Appliquer le plan de routes aux assignations (critère 6.5 du Devis, ADR-0069) : chaque intervention placée sur la
 * route d'un intervenant lui est confiée — remplaçant, avec un motif, celui qui la tenait —, sous les mêmes contrôles
 * qu'une assignation (critère 5.3); chaque intervenant touché reçoit un avis. Rien n'est écrit tant que tout n'est
 * pas décidé : un conflit bloquant refuse le tout. Chaque intervenant avisé reçoit aussi, dans la même transaction,
 * une notification « Votre tournée a changé », poussée ensuite par les canaux de l'établissement (ADR-0095).
 */
public class AppliquerLePlanDeRoutes {

    private final AccesALaPlanification acces;
    private final ControleurDesAssignations controleur;
    private final DepotRoutes routes;
    private final DepotAvisDAffectation avis;
    private final TransactionUnique transaction;
    private final EmettreDesNotifications notifications;

    public AppliquerLePlanDeRoutes(SourcesDeLaPlanification sources, DepotRoutes routes, DepotAvisDAffectation avis,
                                   EcritureNotifiee ecriture) {
        this.acces = new AccesALaPlanification(sources);
        this.controleur = new ControleurDesAssignations(acces);
        this.routes = routes;
        this.avis = avis;
        this.transaction = ecriture.transaction();
        this.notifications = ecriture.notifications();
    }

    /**
     * Le jour du plan, le motif de la réaffectation (référentiel « motif-de-transfert ») et sa précision, et le motif
     * qui accepte les avertissements des contrôles, s'il y en a; la dérogation, si la personne demande de lever les
     * conflits bloquants (US-585).
     */
    public record CommandeApplication(LocalDate jour, UUID motif, String precision, String motifDAcceptation,
                                      boolean derogation) {

        /** Une application sans dérogation. */
        public CommandeApplication(LocalDate jour, UUID motif, String precision, String motifDAcceptation) {
            this(jour, motif, precision, motifDAcceptation, false);
        }
    }

    public record VueChangement(String occurrence, String sortant, String entrant) {
    }

    public record VueMaintien(String occurrence, String intervenant, String raison, String enClair) {
    }

    /**
     * Ce que l'application a changé, et les conflits acceptés pour le faire : avertissements, et conflits bloquants
     * levés par dérogation (US-585), que le journal nomme comme à l'assignation.
     */
    public record VueApplication(int version, List<VueChangement> changements, List<VueMaintien> maintenues,
                                 List<VueConflit> avertissementsAcceptes, int avisEmis) implements PrecisionAuJournal {

        @Override
        public String precisionAuJournal() {
            return ConflitsAuJournal.precision(ConflitsAuJournal.titreDesAcceptes(avertissementsAcceptes),
                    avertissementsAcceptes);
        }
    }

    @Journalise(ActeJournalise.APPLIQUER_LE_PLAN_DE_ROUTES)
    public VueApplication appliquer(ContexteAutorisation contexte, UUID equipe, CommandeApplication commande) {
        AccesALaPlanification.exigerLaPlanification(contexte);
        if (commande == null || commande.jour() == null) {
            throw new RegleMetierViolee("refus.application.planification.choisissez-jour-plan-appliquer",
                    "Choisissez le jour du plan à appliquer.");
        }
        Equipe lue = acces.equipe(contexte, equipe, AccesALaPlanification.PLANIFIER);
        VersionDePlan version = routes.derniere(contexte, lue.identifiant(), commande.jour())
                .orElseThrow(() -> new RegleMetierViolee("refus.application.planification.aucun-plan-routes-jour-optimisez-abord-routes",
                        "Aucun plan de routes pour ce jour : optimisez d'abord les "
                        + "routes."));
        ValeurDeReferentiel motif = acces.sources().referentiels().exigerActive(contexte.etablissement(),
                ReferentielsDeLaPlanification.MOTIF_DE_TRANSFERT, commande.motif());
        MotifDeChangement changement = MotifDeChangement.de(motif.id(), commande.precision());
        Instant maintenant = acces.horloge(contexte).instant();
        Map<UUID, OccurrenceDIntervention> occurrences = occurrences(contexte, lue, version.plan());
        ApplicationDuPlan.Resultat resultat = ApplicationDuPlan.calculer(version.plan(), etats(occurrences,
                maintenant));
        Map<Placement, List<Conflit>> conflits = controler(contexte, resultat.changements(), occurrences);
        List<Conflit> acceptes = AssignerLesIntervenants.trancher(acces, contexte,
                conflits.values().stream().flatMap(List::stream).toList(), AssignerLesIntervenants.acceptation(contexte,
                        commande.motifDAcceptation(), commande.derogation()));
        String raison = enClair(motif, changement);
        List<AvisDAffectation> emis = transaction.executer(() -> ecrire(contexte, conflits, changement, raison,
                commande.motifDAcceptation()));
        LectureDeLAgenda lecture = LectureDeLAgenda.pour(acces, contexte, List.of());
        return new VueApplication(version.numero(), resultat.changements().stream()
                .map(une -> new VueChangement(une.occurrence().toString(), une.sortant().orElse(null), une.entrant()))
                .toList(), resultat.maintenues().stream().map(une -> new VueMaintien(une.occurrence().toString(),
                        une.intervenant(), une.raison().name(), une.raison().enClair())).toList(),
                acceptes.stream().map(lecture::vueConflit).toList(), emis.size());
    }

    /** Les occurrences changées de mains et les avis, en une transaction. */
    private List<AvisDAffectation> ecrire(ContexteAutorisation contexte, Map<Placement, List<Conflit>> conflits,
                                          MotifDeChangement changement, String raison, String motifDAcceptation) {
        String par = contexte.identifiantUtilisateur();
        Instant maintenant = acces.horloge(contexte).instant();
        List<AvisDAffectation> emis = new ArrayList<>();
        conflits.forEach((placement, siens) -> {
            Participant entrant = new Participant(placement.intervenant(), par, maintenant, motifDAcceptation, siens);
            OccurrenceDIntervention occurrence = placement.occurrence();
            acces.sources().interventions().enregistrer(placement.remplace()
                    .map(sortant -> occurrence.remplacer(new Retrait(sortant, placement.intervenant(), changement, par,
                            maintenant, Optional.empty()), entrant))
                    .orElseGet(() -> occurrence.accueillir(List.of(entrant))));
            emis.add(avis(contexte, occurrence, placement.intervenant(), AvisDAffectation.Nature.CONFIEE, raison,
                    maintenant));
            placement.remplace().ifPresent(sortant -> emis.add(avis(contexte, occurrence, sortant,
                    AvisDAffectation.Nature.RETIREE, raison, maintenant)));
        });
        avis.ajouter(emis);
        notifier(contexte, emis, maintenant);
        return emis;
    }

    /** Une notification par intervenant avisé, sans rien de l'intervention : l'avis, lui, se lit à l'agenda. */
    private void notifier(ContexteAutorisation contexte, List<AvisDAffectation> emis, Instant maintenant) {
        if (emis.isEmpty()) {
            return;
        }
        notifications.emettre(contexte.etablissement(), SujetDeNotification.TOURNEE_MODIFIEE,
                emis.stream().map(AvisDAffectation::intervenant).toList(), "avis:" + emis.get(0).identifiant(),
                maintenant);
    }

    /** Les occurrences du plan qui existent encore dans l'équipe. */
    private Map<UUID, OccurrenceDIntervention> occurrences(ContexteAutorisation contexte, Equipe equipe,
                                                           PlanDeRoutes plan) {
        Map<UUID, OccurrenceDIntervention> trouvees = new LinkedHashMap<>();
        plan.routes().stream().flatMap(route -> route.etapes().stream()).forEach(etape -> acces.sources()
                .interventions().occurrence(contexte, etape.occurrence())
                .filter(occurrence -> occurrence.equipe().equals(equipe.identifiant()))
                .ifPresent(occurrence -> trouvees.put(etape.occurrence(), occurrence)));
        return trouvees;
    }

    private static Map<UUID, EtatDeLOccurrence> etats(Map<UUID, OccurrenceDIntervention> occurrences,
                                                      Instant maintenant) {
        return occurrences.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey,
                entree -> new EtatDeLOccurrence(entree.getValue().intervenants(), entree.getValue().estPrevue(),
                        !entree.getValue().periode().debut().isAfter(maintenant))));
    }

    /** Les contrôles d'assignation, par intervention : chacune a ses compétences requises. */
    private Map<Placement, List<Conflit>> controler(ContexteAutorisation contexte, List<Changement> changements,
                                                    Map<UUID, OccurrenceDIntervention> occurrences) {
        Map<UUID, List<Placement>> parIntervention = new LinkedHashMap<>();
        for (Changement changement : changements) {
            OccurrenceDIntervention occurrence = occurrences.get(changement.occurrence());
            Placement placement = changement.sortant()
                    .map(sortant -> Placement.enRemplacement(occurrence, changement.entrant(), sortant))
                    .orElseGet(() -> new Placement(occurrence, changement.entrant()));
            parIntervention.computeIfAbsent(occurrence.intervention(), cle -> new ArrayList<>()).add(placement);
        }
        Map<Placement, List<Conflit>> conflits = new LinkedHashMap<>();
        parIntervention.values().forEach(placements -> conflits.putAll(controleur.controler(contexte, placements,
                PlanifierLesInterventions.intervention(acces, contexte, placements.get(0).occurrence())
                        .caracteristiques().competencesRequises())));
        return conflits;
    }

    private static String enClair(ValeurDeReferentiel motif, MotifDeChangement changement) {
        String libelle = "Plan de routes — " + motif.libelles().francais();
        return changement.precision().map(precision -> libelle + " : " + precision).orElse(libelle);
    }

    private AvisDAffectation avis(ContexteAutorisation contexte, OccurrenceDIntervention occurrence,
                                  String intervenant, AvisDAffectation.Nature nature, String motif, Instant le) {
        return new AvisDAffectation(acces.nouvelIdentifiant(), contexte.etablissement(), intervenant,
                occurrence.identifiant(), occurrence.periode().debut(), nature, motif, contexte.identifiantUtilisateur(),
                le, Optional.empty());
    }
}
