package ca.vinaitsolution.telesoin.application.planification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.ContinuiteEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.HorairesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PlanificationEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.doubles.RoutesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.SocleOrganisationnelEnMemoire;
import ca.vinaitsolution.telesoin.application.horaire.CalculerLesDisponibilites;
import ca.vinaitsolution.telesoin.application.horaire.GererLesAbsences;
import ca.vinaitsolution.telesoin.application.horaire.GererLesHoraires.CommandeHoraire;
import ca.vinaitsolution.telesoin.application.horaire.GererLesHoraires.CommandeQuart;
import ca.vinaitsolution.telesoin.application.horaire.GererLesHoraires;
import ca.vinaitsolution.telesoin.application.horaire.SourcesDesHoraires;
import ca.vinaitsolution.telesoin.application.planification.AssignerLesIntervenants.CommandeAssignation;
import ca.vinaitsolution.telesoin.application.planification.PlanifierLesInterventions.CommandeIntervention;
import ca.vinaitsolution.telesoin.application.planification.PlanifierLesInterventions.CommandeRecurrence;
import ca.vinaitsolution.telesoin.application.planification.RemplacerUnIntervenant.CommandeRemplacement;
import ca.vinaitsolution.telesoin.application.planification.SuspendreLesServices.CommandeReprise;
import ca.vinaitsolution.telesoin.application.planification.SuspendreLesServices.CommandeSuspension;
import ca.vinaitsolution.telesoin.application.planification.TransfererLaCharge.CommandeRetour;
import ca.vinaitsolution.telesoin.application.planification.TransfererLaCharge.CommandeTransfert;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaContinuite.VueApercu;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaContinuite.VueElement;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaContinuite.VueOccurrenceARemplacer;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaContinuite.VuePropositionDeContinuite;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaContinuite.VueRemplacant;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaContinuite.VueSuspension;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaContinuite.VueTransfert;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueAssignation;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueOccurrence;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueParticipant;
import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeDAccesAuDossier;
import ca.vinaitsolution.telesoin.domain.continuite.ElementDeCharge;
import ca.vinaitsolution.telesoin.domain.continuite.NatureDeCharge;
import ca.vinaitsolution.telesoin.domain.horaire.ReferentielsDesHoraires;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.PointDeService;
import ca.vinaitsolution.telesoin.domain.organisation.PortDAttache;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partage.UsagerInscrit;
import ca.vinaitsolution.telesoin.domain.planification.FrequenceDeRecurrence;
import ca.vinaitsolution.telesoin.domain.planification.RattachementsDeLUsager;
import ca.vinaitsolution.telesoin.domain.planification.ReferentielsDeLaPlanification;
import ca.vinaitsolution.telesoin.domain.planification.RegleDesConflits;
import ca.vinaitsolution.telesoin.domain.route.Coordonnees;
import ca.vinaitsolution.telesoin.domain.route.Geocodeur;
import ca.vinaitsolution.telesoin.domain.route.MatriceDeDeplacements;
import ca.vinaitsolution.telesoin.domain.usager.ConsigneExigeantDeuxIntervenants;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Critères 2.7, 5.5, 5.11 et 5.12 — remplacer un intervenant absent, suspendre et reprendre les services
 * d'un usager, transférer le suivi d'un usager ou toute une charge, après aperçu (ADR-0044). Aujourd'hui :
 * lundi 23 novembre 2026, 10 h, à Toronto. L'équipe SAD compte inf.a (horaire de semaine, 8 h à 16 h),
 * inf.b (sans horaire) et le pilote; l'équipe de nuit compte inf.c.
 */
@DisplayName("Continuité des suivis (critères 2.7, 5.5, 5.11, 5.12)")
class ContinuiteApplicationTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    private static final Instant MAINTENANT = Instant.parse("2026-11-23T15:00:00Z");
    private static final LocalDate LUNDI = LocalDate.of(2026, 11, 23);
    private static final LocalDate MARDI = LUNDI.plusDays(1);
    private static final LocalDate MERCREDI = LUNDI.plusDays(2);
    private static final LocalDate JEUDI = LUNDI.plusDays(3);
    private static final String ACCEPTE = "Seule disponible";

    private final ContexteAutorisation pilote = en("pilote", Role.ROLE_TS_PILOTAGE);
    private final ContexteAutorisation infA = en("inf.a", Role.ROLE_TS_INTERVENANT);
    private final ContexteAutorisation piloteDeNuit = en("pilote.nuit", Role.ROLE_TS_PILOTAGE)
            .avecPermissions(Set.of(AccesALaPlanification.CONTINUITE, AccesALaPlanification.PLANIFIER))
            .avecPortee(Set.of(AccesALaPlanification.CONTINUITE));

    private ReferentielsDEssai referentiels;
    private PlanificationEnMemoire.Interventions depot;
    private PlanificationEnMemoire.Competences competencesDetenues;
    private ContinuiteEnMemoire.Depot continuite;
    private ContinuiteEnMemoire.Transaction transaction;
    private ContinuiteEnMemoire.Charge taches;
    private ContinuiteEnMemoire.Charge demandes;
    private GererLesAbsences absences;
    private PlanifierLesInterventions planifier;
    private AssignerLesIntervenants assigner;
    private ConsulterLAgenda agenda;
    private GererLesCompetences competencesGerees;
    private RemplacerUnIntervenant remplacer;
    private SuspendreLesServices suspendre;
    private TransfererLaCharge transferer;
    private ProposerLaContinuite proposer;
    private HorairesEnMemoire.Absences lesAbsences;
    private final Set<IdentifiantUsager> horsPortee = new HashSet<>();
    private final Map<IdentifiantUsager, List<ConsigneExigeantDeuxIntervenants>> aDeux = new HashMap<>();
    private UUID sad;
    private SourcesDeLaPlanification sources;
    private DepotsEnMemoire.Organisation organisation;
    private IdentifiantUsager louise;
    private IdentifiantUsager paul;

    private static ContexteAutorisation en(String identifiant, Role role) {
        return new ContexteAutorisation(identifiant, ICI, Set.of(), EnumSet.of(role));
    }

    @BeforeEach
    void preparer() {
        organisation = new DepotsEnMemoire.Organisation();
        referentiels = new ReferentielsDEssai();
        sad = UUID.randomUUID();
        organisation.enregistrerEquipe(Equipe.constituer(new IdentifiantEquipe(sad), ICI, "UNITE-1", "Équipe SAD",
                Set.of("inf.a", "inf.b", "pilote")));
        organisation.enregistrerEquipe(Equipe.constituer(new IdentifiantEquipe(UUID.randomUUID()), ICI, "UNITE-1",
                "Nuit", Set.of("inf.c", "pilote.nuit")));
        DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
        louise = inscrire(usagers, "TREL48031212", "Tremblay", "Louise");
        paul = inscrire(usagers, "GAGP48531216", "Gagnon", "Paul");
        AtomicLong compteur = new AtomicLong();
        lesAbsences = new HorairesEnMemoire.Absences();
        SourcesDesHoraires horaires = new SourcesDesHoraires(new HorairesEnMemoire.Horaires(),
                new HorairesEnMemoire.Exceptions(), lesAbsences, organisation,
                new SocleOrganisationnelEnMemoire.Ports(), referentiels.consultation(),
                etablissement -> Clock.fixed(MAINTENANT, TORONTO), () -> new UUID(0xE1, compteur.incrementAndGet()));
        new GererLesHoraires(horaires).fixerLHoraire(pilote, "inf.a", new CommandeHoraire(LUNDI,
                List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY,
                        DayOfWeek.FRIDAY).stream().map(jour -> new CommandeQuart(jour, LocalTime.of(8, 0),
                        LocalTime.of(16, 0), List.of())).toList(), List.of()));
        absences = new GererLesAbsences(horaires);
        depot = new PlanificationEnMemoire.Interventions();
        competencesDetenues = new PlanificationEnMemoire.Competences();
        PorteeDAccesAuDossier portee = new PorteeDAccesAuDossier() {
            @Override
            public UsagerInscrit exigerLEcriture(ContexteAutorisation contexte, String permission,
                                                 IdentifiantUsager usager) {
                exiger(contexte, permission, usager);
                // Ces essais ne portent pas sur l'établissement de l'usager (C-2026-006) : tout usager y est inscrit.
                return UsagerInscrit.exiger(contexte, usager, (session, vise) -> true);
            }

            @Override
            public void exigerLAcces(ContexteAutorisation contexte, IdentifiantUsager usager,
                                     AccesAuDossier.Action action) {
                exiger(contexte, action.permission(), usager);
            }

            @Override
            public void exiger(ContexteAutorisation contexte, String permission, IdentifiantUsager usager) {
                if (horsPortee.contains(usager)) {
                    throw new AccesRefuse("Usager hors de vos équipes.");
                }
            }
        };
        sources = new SourcesDeLaPlanification(depot, competencesDetenues, organisation,
                referentiels.consultation(), etablissement -> Clock.fixed(MAINTENANT, TORONTO),
                () -> new UUID(0xE2, compteur.incrementAndGet()),
                new SourcesDeLaPlanification.Controles(new CalculerLesDisponibilites(horaires),
                        (contexte, intervenant, permission) -> true, etab -> RegleDesConflits.parDefaut(),
                        (contexte, lesUsagers) -> aDeux.entrySet().stream()
                                .filter(entree -> lesUsagers.contains(entree.getKey()))
                                .collect(java.util.stream.Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue))),
                new SourcesDeLaPlanification.Dossiers(usagers, portee, new RattachementsDeLUsager() {
                    @Override
                    public boolean demandeDe(ContexteAutorisation contexte, UUID demande, IdentifiantUsager usager) {
                        return false;
                    }

                    @Override
                    public boolean planDe(ContexteAutorisation contexte, UUID plan, IdentifiantUsager usager) {
                        return false;
                    }
                }, (contexte, lesUsagers) -> java.util.Map.of(), (contexte, vise, jour) -> java.util.Optional.empty()));
        continuite = new ContinuiteEnMemoire.Depot();
        transaction = new ContinuiteEnMemoire.Transaction();
        taches = new ContinuiteEnMemoire.Charge(NatureDeCharge.TACHE);
        demandes = new ContinuiteEnMemoire.Charge(NatureDeCharge.DEMANDE);
        SourcesDeLaContinuite sourcesDeLaContinuite = new SourcesDeLaContinuite(continuite, List.of(taches, demandes),
                transaction);
        planifier = new PlanifierLesInterventions(sources);
        assigner = new AssignerLesIntervenants(sources);
        agenda = new ConsulterLAgenda(sources);
        competencesGerees = new GererLesCompetences(sources);
        remplacer = new RemplacerUnIntervenant(sources);
        suspendre = new SuspendreLesServices(sources, sourcesDeLaContinuite);
        transferer = new TransfererLaCharge(sources, sourcesDeLaContinuite);
        proposer = new ProposerLaContinuite(sources, lesAbsences);
    }

    private static IdentifiantUsager inscrire(DepotsEnMemoire.Usagers usagers, String nam, String nom, String prenom) {
        Usager usager = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie(nam), nom, prenom,
                LocalDate.of(1948, 3, 12), "418-555-0100", null), SourceUsager.SAISIE_MANUELLE, MAINTENANT, "agent");
        usagers.enregistrer(usager);
        return usager.identifiant();
    }

    private UUID valeur(String type, String code) {
        return referentiels.valeur(ICI, type, code);
    }

    private UUID motif(String code) {
        return valeur(ReferentielsDeLaPlanification.MOTIF_DE_TRANSFERT, code);
    }

    private UUID motifDeSuspension(String code) {
        return valeur(ReferentielsDeLaPlanification.MOTIF_DE_SUSPENSION, code);
    }

    private CommandeIntervention visite(IdentifiantUsager usager, String service, LocalDate jour,
                                        CommandeRecurrence recurrence, String... competences) {
        return new CommandeIntervention(sad, usager.valeur(), valeur(ReferentielsDeLOrganisation.SERVICE_OFFERT, service),
                valeur(ReferentielsDeLaPlanification.MODE, "VISITE_A_DOMICILE"),
                valeur(ReferentielsDeLaPlanification.PRIORITE, "REGULIERE"), "12, rue des Érables", 45,
                LocalTime.of(9, 0), LocalTime.of(11, 0), jour, recurrence,
                List.of(competences).stream().map(code -> valeur(ReferentielsDeLaPlanification.COMPETENCE, code))
                        .toList(), null, null);
    }

    /** Une visite à l'usager ce jour-là, à 9 h, assignée à inf.a. */
    private VueOccurrence visiteDeInfA(IdentifiantUsager usager, LocalDate jour, String... competences) {
        for (String code : competences) {
            UUID competence = valeur(ReferentielsDeLaPlanification.COMPETENCE, code);
            if (competencesDetenues.de(pilote, "inf.a").stream()
                    .noneMatch(detenue -> detenue.competence().valeur().equals(competence))) {
                competencesGerees.attribuer(pilote, "inf.a", competence);
            }
        }
        VueOccurrence occurrence = planifier.planifier(pilote, visite(usager, "SOINS_INFIRMIERS", jour, null,
                competences)).occurrences().getFirst();
        return assigner.assigner(pilote, occurrence.identifiant(), new CommandeAssignation(List.of("inf.a"), false,
                ACCEPTE)).occurrences().getFirst();
    }

    private static AssignationRefusee refus(Runnable geste) {
        try {
            geste.run();
        } catch (AssignationRefusee refus) {
            return refus;
        }
        throw new AssertionError("un refus était attendu");
    }

    private CommandeRemplacement versInfB(String motifDAcceptation, boolean suite) {
        return new CommandeRemplacement("inf.a", "inf.b", motif("ABSENCE_DE_L_INTERVENANT"), "Congé de maladie", suite,
                motifDAcceptation);
    }

    private OccurrenceDuDepot lire(String identifiant) {
        return new OccurrenceDuDepot(depot.occurrences.get(UUID.fromString(identifiant)));
    }

    private record OccurrenceDuDepot(ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention o) {
    }

    @Nested
    @DisplayName("Remplaçants classés par territoire et temps de trajet (US-598; 6.5; addenda 2, Q11)")
    class ProximiteDesRemplacants {

        private static final String LIEU_DE_LA_VISITE = "12, rue des Érables";
        private static final String VISITE_PRECEDENTE = "5, avenue Précédente";
        private static final String CLSC_NORD = "1, rue du CLSC";
        private static final String CLSC_SUD = "9, rue du Sud";
        private static final Coordonnees ARRIVEE = new Coordonnees(46.80, -71.20);
        private static final Map<String, Coordonnees> CARTE = Map.of(LIEU_DE_LA_VISITE, ARRIVEE,
                VISITE_PRECEDENTE, new Coordonnees(46.81, -71.21), CLSC_NORD, new Coordonnees(46.82, -71.22),
                CLSC_SUD, new Coordonnees(46.70, -71.30));
        /** Secondes de trajet de chaque point de départ jusqu'à la visite. */
        private static final Map<Coordonnees, Long> TRAJETS = Map.of(CARTE.get(VISITE_PRECEDENTE), 590L,
                CARTE.get(CLSC_NORD), 900L, CARTE.get(CLSC_SUD), 1_500L);

        private final List<String> geocodees = new ArrayList<>();
        private final RoutesEnMemoire.Lieux lieux = new RoutesEnMemoire.Lieux();
        private final SocleOrganisationnelEnMemoire.Ports ports = new SocleOrganisationnelEnMemoire.Ports();

        @BeforeEach
        void territoires() {
            organisation.enregistrerPointDeService(new PointDeService("UNITE-1", ICI, "T-NORD", "CLSC du Nord",
                    CLSC_NORD, Optional.empty(), Set.of(), true));
            organisation.enregistrerPointDeService(new PointDeService("UNITE-2", ICI, "T-SUD", "CLSC du Sud", CLSC_SUD,
                    Optional.empty(), Set.of(), true));
            ports.enregistrer(new PortDAttache(ICI, "pilote", "UNITE-2"));
        }

        private Geocodeur geocodeur() {
            return adresse -> {
                geocodees.add(adresse);
                return Optional.ofNullable(CARTE.get(adresse));
            };
        }

        private static MatriceDeDeplacements matrice(List<Coordonnees> points) {
            int n = points.size();
            long[][] durees = new long[n][n];
            for (int de = 0; de < n; de++) {
                durees[de][0] = TRAJETS.getOrDefault(points.get(de), MatriceDeDeplacements.INACCESSIBLE);
            }
            return new MatriceDeDeplacements(durees, new long[n][n]);
        }

        private RemplacerUnIntervenant avec(MatriceDeDeplacements.Calcul calcul) {
            return new RemplacerUnIntervenant(sources,
                    new RemplacerUnIntervenant.MoteursDeProximite(geocodeur(), calcul, lieux, ports));
        }

        /** Une visite d'inf.b à 7 h, avant celle d'inf.a : elle part de là. */
        private void visitePrecedenteDeInfB() {
            CommandeIntervention tot = new CommandeIntervention(sad, paul.valeur(),
                    valeur(ReferentielsDeLOrganisation.SERVICE_OFFERT, "SOINS_INFIRMIERS"),
                    valeur(ReferentielsDeLaPlanification.MODE, "VISITE_A_DOMICILE"),
                    valeur(ReferentielsDeLaPlanification.PRIORITE, "REGULIERE"), VISITE_PRECEDENTE, 45,
                    LocalTime.of(7, 0), LocalTime.of(8, 0), MARDI, null, List.of(), null, null);
            VueOccurrence occurrence = planifier.planifier(pilote, tot).occurrences().getFirst();
            assigner.assigner(pilote, occurrence.identifiant(), new CommandeAssignation(List.of("inf.b"), false,
                    ACCEPTE));
        }

        @Test
        @DisplayName("le territoire d'abord, puis le trajet depuis la visite précédente, à défaut le port d'attache")
        void classes() {
            visitePrecedenteDeInfB();
            VueOccurrence occurrence = visiteDeInfA(louise, MARDI);
            List<VueRemplacant> proposes = avec(ProximiteDesRemplacants::matrice)
                    .remplacants(pilote, occurrence.identifiant(), "inf.a");
            assertThat(proposes).extracting(VueRemplacant::intervenant).containsExactly("inf.b", "pilote");
            assertThat(proposes).extracting(VueRemplacant::memeTerritoire).containsExactly(true, false);
            // 590 s : la minute entamée compte; pilote part de son port d'attache, au territoire du Sud.
            assertThat(proposes).extracting(VueRemplacant::trajetMinutes).containsExactly(10L, 25L);

            int appels = geocodees.size();
            avec(ProximiteDesRemplacants::matrice).remplacants(pilote, occurrence.identifiant(), "inf.a");
            assertThat(geocodees).as("les lieux connus se relisent du cache").hasSize(appels);
        }

        @Test
        @DisplayName("sans visite précédente ni port d'attache, le trajet part du point de service de l'équipe")
        void depuisLEquipe() {
            VueOccurrence occurrence = visiteDeInfA(louise, MARDI);
            List<VueRemplacant> proposes = avec(ProximiteDesRemplacants::matrice)
                    .remplacants(pilote, occurrence.identifiant(), "inf.a");
            assertThat(proposes).filteredOn(vue -> vue.intervenant().equals("inf.b")).singleElement()
                    .satisfies(vue -> assertThat(vue.trajetMinutes()).isEqualTo(15L));
        }

        @Test
        @DisplayName("Q11, « lorsque l'information est disponible » : moteur absent, lieu introuvable, aucun chemin")
        void informationIndisponible() {
            VueOccurrence occurrence = visiteDeInfA(louise, MARDI);
            List<VueRemplacant> sansMoteur = avec(points -> {
                throw new IllegalStateException("Le moteur d'itinéraires ne répond pas.");
            }).remplacants(pilote, occurrence.identifiant(), "inf.a");
            assertThat(sansMoteur).extracting(VueRemplacant::trajetMinutes).containsOnlyNulls();
            assertThat(sansMoteur).extracting(VueRemplacant::intervenant).containsExactly("inf.b", "pilote");

            List<VueRemplacant> sansChemin = avec(points -> matrice(List.of(points.getFirst(),
                    new Coordonnees(0, 0), new Coordonnees(0, 0)))).remplacants(pilote, occurrence.identifiant(), "inf.a");
            assertThat(sansChemin).extracting(VueRemplacant::trajetMinutes).containsOnlyNulls();

            VueOccurrence ailleurs = planifier.planifier(pilote, new CommandeIntervention(sad, paul.valeur(),
                    valeur(ReferentielsDeLOrganisation.SERVICE_OFFERT, "SOINS_INFIRMIERS"),
                    valeur(ReferentielsDeLaPlanification.MODE, "VISITE_A_DOMICILE"),
                    valeur(ReferentielsDeLaPlanification.PRIORITE, "REGULIERE"), "Rang introuvable", 45,
                    LocalTime.of(13, 0), LocalTime.of(14, 0), MERCREDI, null, List.of(), null, null))
                    .occurrences().getFirst();
            assigner.assigner(pilote, ailleurs.identifiant(), new CommandeAssignation(List.of("inf.a"), false, ACCEPTE));
            assertThat(avec(ProximiteDesRemplacants::matrice).remplacants(pilote, ailleurs.identifiant(), "inf.a"))
                    .extracting(VueRemplacant::trajetMinutes).containsOnlyNulls();
        }

        @Test
        @DisplayName("sans moteurs, les remplaçants se classent par les seuls contrôles, sans territoire ni trajet")
        void sansMoteurs() {
            VueOccurrence occurrence = visiteDeInfA(louise, MARDI);
            assertThat(remplacer.remplacants(pilote, occurrence.identifiant(), "inf.a"))
                    .allSatisfy(vue -> {
                        assertThat(vue.memeTerritoire()).isFalse();
                        assertThat(vue.trajetMinutes()).isNull();
                    });
        }
    }

    @Nested
    @DisplayName("Remplacer un intervenant absent (2.7, 5.5)")
    class Remplacer {

        @Test
        @DisplayName("les interventions à venir de l'absente, chacune dite indisponible ou non")
        void aRemplacer() {
            VueOccurrence mardi = visiteDeInfA(louise, MARDI);
            VueOccurrence mercredi = visiteDeInfA(paul, MERCREDI);
            absences.declarer(pilote, "inf.a", new GererLesAbsences.CommandeAbsence(
                    valeur(ReferentielsDesHoraires.TYPE_D_ABSENCE, "MALADIE"), LocalDateTime.of(2026, 11, 24, 8, 0),
                    LocalDateTime.of(2026, 11, 24, 16, 0), null));
            List<VueOccurrenceARemplacer> lues = remplacer.occurrencesARemplacer(pilote, "inf.a", null, null);
            assertThat(lues).extracting(lue -> lue.occurrence().identifiant())
                    .containsExactly(mardi.identifiant(), mercredi.identifiant());
            assertThat(lues).extracting(VueOccurrenceARemplacer::indisponible).containsExactly(true, false);
            assertThat(remplacer.occurrencesARemplacer(pilote, "inf.a", MERCREDI, MERCREDI)).hasSize(1);
        }

        @Test
        @DisplayName("une période d'au plus un trimestre, qui finit après son début; un intervenant connu")
        void periode() {
            assertThatThrownBy(() -> remplacer.occurrencesARemplacer(pilote, "inf.a", MARDI, LUNDI))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> remplacer.occurrencesARemplacer(pilote, "inf.a", LUNDI, LUNDI.plusDays(90)))
                    .hasMessageContaining("90 jours");
            assertThatThrownBy(() -> remplacer.occurrencesARemplacer(pilote, "inconnu", null, null))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> remplacer.occurrencesARemplacer(infA, "inf.a", null, null))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("les remplaçants de l'équipe, passés aux contrôles : un conflit bloquant ne se propose pas")
        void remplacants() {
            VueOccurrence occurrence = visiteDeInfA(louise, MARDI);
            List<VueRemplacant> proposes = remplacer.remplacants(pilote, occurrence.identifiant(), "inf.a");
            assertThat(proposes).extracting(VueRemplacant::intervenant).containsExactlyInAnyOrder("inf.b", "pilote");
            assertThat(proposes).allMatch(VueRemplacant::proposable);
            assertThat(proposes.getFirst().conflits()).extracting(conflit -> conflit.nature())
                    .containsExactly("INDISPONIBILITE");
            VueOccurrence permis = visiteDeInfA(paul, MERCREDI, "PERMIS_DE_CONDUIRE");
            assertThat(remplacer.remplacants(pilote, permis.identifiant(), "inf.a"))
                    .noneMatch(VueRemplacant::proposable);
            assertThatThrownBy(() -> remplacer.remplacants(pilote, occurrence.identifiant(), "inf.b"))
                    .hasMessageContaining("participe à cette occurrence");
            assertThatThrownBy(() -> remplacer.remplacants(pilote, occurrence.identifiant(), null))
                    .hasMessageContaining("participe à cette occurrence");
        }

        @Test
        @DisplayName("des avertissements sans motif refusent (409); avec un motif, le remplacement est tracé")
        void remplacer() {
            VueOccurrence occurrence = visiteDeInfA(louise, MARDI);
            assertThat(refus(() -> remplacer.remplacer(pilote, occurrence.identifiant(), versInfB(null, false)))
                    .estBloquee()).isFalse();
            VueAssignation faite = remplacer.remplacer(pilote, occurrence.identifiant(), versInfB(ACCEPTE, false));
            VueOccurrence remplacee = faite.occurrences().getFirst();
            assertThat(remplacee.participants()).extracting(VueParticipant::intervenant).containsExactly("inf.b");
            assertThat(remplacee.remplacements()).singleElement().satisfies(remplacement -> {
                assertThat(remplacement.intervenant()).isEqualTo("inf.a");
                assertThat(remplacement.remplacant()).isEqualTo("inf.b");
                assertThat(remplacement.motif()).isEqualTo("Absence de l'intervenant");
                assertThat(remplacement.precision()).isEqualTo("Congé de maladie");
                assertThat(remplacement.par()).isEqualTo("pilote");
                assertThat(remplacement.le()).isEqualTo("2026-11-23 10:00");
            });
            assertThat(faite.avertissementsAcceptes()).extracting(conflit -> conflit.nature())
                    .containsExactly("INDISPONIBILITE");
            assertThat(agenda.agendaDe(pilote, "inf.a", ConsulterLAgenda.Etendue.SEMAINE, MARDI).jours().stream()
                    .flatMap(jour -> jour.occurrences().stream()).toList()).isEmpty();
        }

        @Test
        @DisplayName("toute la suite de la série où l'intervenant figure, d'un seul geste")
        void suite() {
            VueOccurrence premiere = planifier.planifier(pilote, visite(louise, "SOINS_INFIRMIERS", MARDI,
                    new CommandeRecurrence(FrequenceDeRecurrence.QUOTIDIENNE, 1, null, null, 3)))
                    .occurrences().getFirst();
            assigner.assigner(pilote, premiere.identifiant(), new CommandeAssignation(List.of("inf.a"), true, ACCEPTE));
            VueAssignation faite = remplacer.remplacer(pilote, premiere.identifiant(), versInfB(ACCEPTE, true));
            assertThat(faite.occurrences()).hasSize(3).allSatisfy(remplacee -> assertThat(remplacee.participants())
                    .extracting(VueParticipant::intervenant).containsExactly("inf.b"));
        }

        @Test
        @DisplayName("un conflit bloquant refuse (422); motif et intervenants exigés; occurrence prévue seulement")
        void refusDuGeste() {
            VueOccurrence permis = visiteDeInfA(paul, MERCREDI, "PERMIS_DE_CONDUIRE");
            assertThat(refus(() -> remplacer.remplacer(pilote, permis.identifiant(),
                    versInfB(ACCEPTE, false))).estBloquee()).isTrue();
            VueOccurrence occurrence = visiteDeInfA(louise, MARDI);
            assertThatThrownBy(() -> remplacer.remplacer(pilote, occurrence.identifiant(), null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> remplacer.remplacer(pilote, occurrence.identifiant(), new CommandeRemplacement(
                    "inf.a", "inf.b", null, null, false, ACCEPTE))).hasMessageContaining("motif-de-transfert");
            assertThatThrownBy(() -> remplacer.remplacer(pilote, occurrence.identifiant(), new CommandeRemplacement(
                    "inf.a", "inconnu", motif("AUTRE"), null, false, ACCEPTE)))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> remplacer.remplacer(infA, occurrence.identifiant(), versInfB(ACCEPTE, false)))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> remplacer.remplacer(piloteDeNuit, occurrence.identifiant(),
                    versInfB(ACCEPTE, false))).isInstanceOf(AccesRefuse.class);
            planifier.annuler(pilote, occurrence.identifiant(), "Usager décédé");
            assertThatThrownBy(() -> remplacer.remplacer(pilote, occurrence.identifiant(), versInfB(ACCEPTE, false)))
                    .hasMessageContaining("prévue");
            assertThatThrownBy(() -> remplacer.remplacer(pilote, UUID.randomUUID().toString(),
                    versInfB(ACCEPTE, false))).isInstanceOf(RessourceIntrouvable.class);
        }
    }

    @Nested
    @DisplayName("Suspendre et reprendre les services (5.11)")
    class Suspendre {

        private CommandeSuspension hospitalisation(LocalDate du, LocalDate au, List<UUID> services) {
            return new CommandeSuspension(motifDeSuspension("HOSPITALISATION"), "Hôpital de l'Enfant-Jésus", du, au,
                    services);
        }

        @Test
        @DisplayName("les occurrences à venir de l'usager sont suspendues, gardées et listées; l'agenda le dit")
        void suspendre() {
            VueOccurrence mardi = visiteDeInfA(louise, MARDI);
            VueOccurrence jeudi = visiteDeInfA(louise, JEUDI);
            VueOccurrence autre = visiteDeInfA(paul, MARDI.plusWeeks(1));
            VueSuspension suspension = suspendre.suspendre(pilote, louise.valeur(), hospitalisation(MARDI, null, null));
            assertThat(suspension.nombreSuspendues()).isEqualTo(2);
            assertThat(suspension.enCours()).isTrue();
            assertThat(suspension.au()).isNull();
            assertThat(suspension.motif().libelle()).isEqualTo("Hospitalisation");
            assertThat(suspension.precision()).isEqualTo("Hôpital de l'Enfant-Jésus");
            assertThat(suspension.par()).isEqualTo("pilote");
            assertThat(suspension.le()).isEqualTo("2026-11-23 10:00");
            assertThat(suspension.occurrences()).extracting(VueOccurrence::identifiant)
                    .containsExactly(mardi.identifiant(), jeudi.identifiant());
            assertThat(suspension.occurrences()).extracting(VueOccurrence::statut).containsOnly("SUSPENDUE");
            assertThat(suspension.occurrences().getFirst().participants()).extracting(VueParticipant::intervenant)
                    .containsExactly("inf.a");
            assertThat(lire(autre.identifiant()).o().estPrevue()).isTrue();
            assertThat(transaction.ouvertes).isEqualTo(1);
            assertThatThrownBy(() -> assigner.assigner(pilote, mardi.identifiant(),
                    new CommandeAssignation(List.of("inf.b"), false, ACCEPTE))).hasMessageContaining("suspendue");
            assertThat(remplacer.occurrencesARemplacer(pilote, "inf.a", null, null))
                    .extracting(lue -> lue.occurrence().identifiant()).containsExactly(autre.identifiant());
        }

        @Test
        @DisplayName("certains services seulement, sur une période bornée")
        void services() {
            VueOccurrence soins = visiteDeInfA(louise, MARDI);
            VueOccurrence aide = planifier.planifier(pilote, visite(louise, "AIDE_A_DOMICILE", MARDI, null))
                    .occurrences().getFirst();
            VueOccurrence apres = visiteDeInfA(louise, JEUDI);
            VueSuspension suspension = suspendre.suspendre(pilote, louise.valeur(), hospitalisation(MARDI, MERCREDI,
                    List.of(valeur(ReferentielsDeLOrganisation.SERVICE_OFFERT, "SOINS_INFIRMIERS"))));
            assertThat(suspension.occurrences()).extracting(VueOccurrence::identifiant)
                    .containsExactly(soins.identifiant());
            assertThat(suspension.services()).extracting(choix -> choix.libelle()).containsExactly("Soins infirmiers");
            assertThat(suspension.au()).isEqualTo(MERCREDI.toString());
            assertThat(lire(aide.identifiant()).o().estPrevue()).isTrue();
            assertThat(lire(apres.identifiant()).o().estPrevue()).isTrue();
        }

        @Test
        @DisplayName("la reprise rend les occurrences à compter de son jour; celles d'avant restent suspendues")
        void reprendre() {
            VueOccurrence mardi = visiteDeInfA(louise, MARDI);
            VueOccurrence jeudi = visiteDeInfA(louise, JEUDI);
            VueSuspension suspension = suspendre.suspendre(pilote, louise.valeur(), hospitalisation(MARDI, null, null));
            VueSuspension reprise = suspendre.reprendre(pilote, suspension.identifiant(),
                    new CommandeReprise(MERCREDI, "Retour à domicile"));
            assertThat(reprise.enCours()).isFalse();
            assertThat(reprise.reprise().le()).isEqualTo(MERCREDI.toString());
            assertThat(reprise.reprise().note()).isEqualTo("Retour à domicile");
            assertThat(reprise.nombreReprises()).isEqualTo(1);
            assertThat(lire(mardi.identifiant()).o().estSuspendue()).isTrue();
            assertThat(lire(jeudi.identifiant()).o().estPrevue()).isTrue();
            assertThatThrownBy(() -> suspendre.reprendre(pilote, suspension.identifiant(),
                    new CommandeReprise(JEUDI, null))).hasMessageContaining("déjà repris");
            assertThat(suspendre.suspensionsDe(pilote, louise.valeur())).singleElement()
                    .satisfies(lue -> assertThat(lue.reprise()).isNotNull());
            assertThat(suspendre.suspensionsDe(pilote, paul.valeur())).isEmpty();
        }

        @Test
        @DisplayName("refus : passé, sans jour, sans motif, usager inconnu ou hors portée, droit absent")
        void refusDuGeste() {
            UUID usager = louise.valeur();
            assertThatThrownBy(() -> suspendre.suspendre(pilote, usager, hospitalisation(LUNDI.minusDays(1), null,
                    null))).hasMessageContaining("passé");
            assertThatThrownBy(() -> suspendre.suspendre(pilote, usager, hospitalisation(null, null, null)))
                    .hasMessageContaining("quel jour");
            assertThatThrownBy(() -> suspendre.suspendre(pilote, usager, null)).hasMessageContaining("quel jour");
            assertThatThrownBy(() -> suspendre.suspendre(pilote, usager, new CommandeSuspension(null, null, MARDI,
                    null, null))).hasMessageContaining("motif-de-suspension");
            assertThatThrownBy(() -> suspendre.suspendre(pilote, UUID.randomUUID(), hospitalisation(MARDI, null,
                    null))).isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> suspendre.suspendre(infA, usager, hospitalisation(MARDI, null, null)))
                    .isInstanceOf(AccesRefuse.class);
            horsPortee.add(louise);
            assertThatThrownBy(() -> suspendre.suspendre(pilote, usager, hospitalisation(MARDI, null, null)))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> suspendre.suspensionsDe(pilote, usager)).isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("refus de reprise : suspension inconnue ou illisible, jour absent")
        void refusDeReprise() {
            VueSuspension suspension = suspendre.suspendre(pilote, louise.valeur(), hospitalisation(MARDI, null, null));
            assertThat(suspension.nombreSuspendues()).isZero();
            assertThatThrownBy(() -> suspendre.reprendre(pilote, UUID.randomUUID().toString(),
                    new CommandeReprise(MERCREDI, null))).isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> suspendre.reprendre(pilote, "illisible", new CommandeReprise(MERCREDI, null)))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> suspendre.reprendre(pilote, suspension.identifiant(), null))
                    .hasMessageContaining("quel jour");
            assertThatThrownBy(() -> suspendre.reprendre(pilote, suspension.identifiant(), new CommandeReprise(null,
                    null))).hasMessageContaining("quel jour");
        }
    }

    @Nested
    @DisplayName("Transférer une charge, après aperçu (2.7, 5.12)")
    class Transferer {

        private CommandeTransfert enBloc(String motifDAcceptation) {
            return new CommandeTransfert("inf.a", "inf.b", null, MARDI, motif("DEPART_DE_L_INTERVENANT"),
                    "Retraite", motifDAcceptation, null);
        }

        private ElementDeCharge tache(IdentifiantUsager usager, String libelle) {
            return new ElementDeCharge(NatureDeCharge.TACHE, UUID.randomUUID(), Optional.of(usager), libelle,
                    Optional.empty());
        }

        @Test
        @DisplayName("l'aperçu nomme tout ce qui passe, ce qui reste et pourquoi, sans rien écrire")
        void apercu() {
            visiteDeInfA(louise, MARDI);
            visiteDeInfA(paul, MERCREDI, "PERMIS_DE_CONDUIRE");
            taches.elements.add(tache(louise, "Rappeler Louise"));
            demandes.offerte = false;
            VueApercu apercu = transferer.apercu(pilote, enBloc(null));
            assertThat(apercu.enBloc()).isTrue();
            assertThat(apercu.elements()).extracting(VueElement::nature)
                    .containsExactly("OCCURRENCE", "OCCURRENCE", "TACHE");
            assertThat(apercu.transferables()).isEqualTo(2);
            assertThat(apercu.laissesEnPlace()).isEqualTo(1);
            assertThat(apercu.avertissements()).isEqualTo(1);
            assertThat(apercu.elements().get(1).empechement()).contains("Compétence ou qualification manquante");
            assertThat(apercu.elements().get(0).avertissements()).extracting(conflit -> conflit.nature())
                    .containsExactly("INDISPONIBILITE");
            assertThat(apercu.naturesNonOffertes()).containsExactly("Demande de services");
            assertThat(continuite.transferts).isEmpty();
            assertThat(taches.transferes).isEmpty();
        }

        @Test
        @DisplayName("l'exécution en une transaction : chaque élément passe par son module, le rapport reste")
        void executer() {
            VueOccurrence mardi = visiteDeInfA(louise, MARDI);
            VueOccurrence permis = visiteDeInfA(paul, MERCREDI, "PERMIS_DE_CONDUIRE");
            taches.elements.add(tache(louise, "Rappeler Louise"));
            assertThat(refus(() -> transferer.transferer(pilote, enBloc(null))).estBloquee()).isFalse();
            assertThat(continuite.transferts).isEmpty();
            VueTransfert transfert = transferer.transferer(pilote, enBloc(ACCEPTE));
            assertThat(transfert.transferes()).isEqualTo(2);
            assertThat(transfert.laissesEnPlace()).isEqualTo(1);
            assertThat(transfert.motif().libelle()).isEqualTo("Départ de l'intervenant");
            assertThat(transfert.precision()).isEqualTo("Retraite");
            assertThat(transfert.motifDAcceptation()).isEqualTo(ACCEPTE);
            assertThat(transfert.le()).isEqualTo("2026-11-23 10:00");
            assertThat(taches.transferes).containsExactly("Rappeler Louise → inf.b : Départ de l'intervenant — Retraite");
            var remplacee = lire(mardi.identifiant()).o();
            assertThat(remplacee.intervenants()).containsExactly("inf.b");
            assertThat(remplacee.retraits().getFirst().transfert()).contains(UUID.fromString(transfert.identifiant()));
            assertThat(lire(permis.identifiant()).o().intervenants()).containsExactly("inf.a");
            assertThat(transferer.transferts(pilote, null)).hasSize(1);
            assertThat(transferer.transferts(pilote, louise.valeur())).hasSize(1);
        }

        @Test
        @DisplayName("le suivi d'un seul usager; sans motif d'acceptation s'il n'y a aucun avertissement")
        void suivi() {
            visiteDeInfA(louise, MARDI);
            VueOccurrence dePaul = visiteDeInfA(paul, MERCREDI);
            taches.elements.add(tache(louise, "Rappeler Louise"));
            taches.elements.add(tache(paul, "Rappeler Paul"));
            CommandeTransfert suivi = new CommandeTransfert("inf.a", "pilote", paul.valeur(), MARDI, motif("AUTRE"),
                    null, null, null);
            assertThat(refus(() -> transferer.transferer(pilote, suivi)).conflits()).isNotEmpty();
            VueTransfert transfert = transferer.transferer(pilote, new CommandeTransfert("inf.a", "pilote",
                    paul.valeur(), MARDI, motif("AUTRE"), null, ACCEPTE, null));
            assertThat(transfert.enBloc()).isFalse();
            assertThat(transfert.usager()).isEqualTo(paul.toString());
            assertThat(transfert.elements()).extracting(VueElement::libelle)
                    .contains("Rappeler Paul").doesNotContain("Rappeler Louise");
            assertThat(lire(dePaul.identifiant()).o().intervenants()).containsExactly("pilote");
            assertThat(transferer.transferts(pilote, louise.valeur())).isEmpty();
        }

        @Test
        @DisplayName("refus : rien à transférer, date passée, même intervenant, hors portée, droit absent")
        void refusDuGeste() {
            assertThatThrownBy(() -> transferer.transferer(pilote, enBloc(ACCEPTE)))
                    .hasMessageContaining("Rien à transférer");
            assertThat(transferer.apercu(pilote, enBloc(null)).elements()).isEmpty();
            assertThatThrownBy(() -> transferer.apercu(pilote, new CommandeTransfert("inf.a", "inf.b", null,
                    LUNDI.minusDays(1), motif("AUTRE"), null, null, null))).hasMessageContaining("aujourd'hui");
            assertThatThrownBy(() -> transferer.apercu(pilote, new CommandeTransfert("inf.a", "inf.a", null, MARDI,
                    motif("AUTRE"), null, null, null))).hasMessageContaining("à un autre");
            assertThatThrownBy(() -> transferer.apercu(pilote, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> transferer.apercu(pilote, new CommandeTransfert("inf.a", "inf.b", null, MARDI,
                    null, null, null, null))).hasMessageContaining("motif-de-transfert");
            assertThatThrownBy(() -> transferer.apercu(pilote, new CommandeTransfert("inf.a", "inconnu", null, MARDI,
                    motif("AUTRE"), null, null, null))).isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> transferer.apercu(infA, enBloc(null))).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> transferer.apercu(piloteDeNuit, enBloc(null))).isInstanceOf(AccesRefuse.class);
            horsPortee.add(louise);
            assertThatThrownBy(() -> transferer.apercu(pilote, new CommandeTransfert("inf.a", "inf.b",
                    louise.valeur(), MARDI, motif("AUTRE"), null, null, null))).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> transferer.transferts(pilote, louise.valeur())).isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("une occurrence où l'intervenant qui reçoit figure déjà reste en place")
        void dejaPresent() {
            VueOccurrence conjointe = visiteDeInfA(louise, MARDI);
            assigner.assigner(pilote, conjointe.identifiant(), new CommandeAssignation(List.of("inf.b"), false,
                    ACCEPTE));
            VueApercu apercu = transferer.apercu(pilote, enBloc(null));
            assertThat(apercu.elements()).singleElement().satisfies(element -> {
                assertThat(element.transferable()).isFalse();
                assertThat(element.empechement()).contains("y figure déjà");
                assertThat(element.avertissements()).isEmpty();
            });
        }
    }

    @Nested
    @DisplayName("Consigne qui exige deux intervenants : mêmes contrôles au remplacement et au transfert (3.5)")
    class InterventionADeux {

        private static final String CONSIGNE = "Intervention à deux : usager au comportement imprévisible";

        private void aDeuxPourLouise() {
            aDeux.put(louise, List.of(new ConsigneExigeantDeuxIntervenants(CONSIGNE, LUNDI, Optional.empty())));
        }

        @Test
        @DisplayName("remplacer l'intervenant seul le laisse seul : refusé (422), aucun remplaçant proposé")
        void remplacerSeul() {
            VueOccurrence occurrence = visiteDeInfA(louise, MARDI);
            aDeuxPourLouise();
            AssignationRefusee blocage = refus(() -> remplacer.remplacer(pilote, occurrence.identifiant(),
                    versInfB(ACCEPTE, false)));
            assertThat(blocage.estBloquee()).isTrue();
            assertThat(blocage.conflits()).extracting(conflit -> conflit.nature()).contains("DEUX_INTERVENANTS_REQUIS");
            assertThat(remplacer.remplacants(pilote, occurrence.identifiant(), "inf.a"))
                    .as("des choix, non des renforts : chacun serait seul").noneMatch(VueRemplacant::proposable)
                    .allSatisfy(remplacant -> assertThat(remplacant.conflits()).extracting(conflit -> conflit.detail())
                            .contains(CONSIGNE));
            assertThat(lire(occurrence.identifiant()).o().intervenants()).containsExactly("inf.a");
        }

        @Test
        @DisplayName("remplacer l'un des deux intervenants garde l'effectif : accepté")
        void remplacerUnDesDeux() {
            VueOccurrence occurrence = visiteDeInfA(louise, MARDI);
            assigner.assigner(pilote, occurrence.identifiant(), new CommandeAssignation(List.of("pilote"), false,
                    ACCEPTE));
            aDeuxPourLouise();
            VueAssignation faite = remplacer.remplacer(pilote, occurrence.identifiant(), versInfB(ACCEPTE, false));
            assertThat(faite.occurrences().getFirst().participants()).extracting(VueParticipant::intervenant)
                    .containsExactlyInAnyOrder("pilote", "inf.b");
            assertThat(faite.avertissementsAcceptes()).extracting(conflit -> conflit.nature())
                    .doesNotContain("DEUX_INTERVENANTS_REQUIS");
        }

        @Test
        @DisplayName("au transfert, l'occurrence d'un intervenant seul reste en place, la consigne dite")
        void transferer() {
            visiteDeInfA(louise, MARDI);
            aDeuxPourLouise();
            VueApercu apercu = transferer.apercu(pilote, new CommandeTransfert("inf.a", "inf.b", null, MARDI,
                    motif("DEPART_DE_L_INTERVENANT"), null, null, null));
            assertThat(apercu.elements()).singleElement().satisfies(element -> {
                assertThat(element.transferable()).isFalse();
                assertThat(element.empechement()).contains("Une consigne de sécurité exige deux intervenants")
                        .contains(CONSIGNE);
            });
        }

        /** Le pilotage, sans la permission de déroger : il remplace et transfère, il ne lève aucun blocage. */
        private final ContexteAutorisation sansDerogation = en("pilote", Role.ROLE_TS_PILOTAGE)
                .avecPermissions(Set.of(AccesALaPlanification.CONTINUITE, AccesALaPlanification.PLANIFIER));

        @Test
        @DisplayName("US-585 : le remplacement bloqué s'offre à la dérogation; demandée et motivée, elle passe, "
                + "consignée avec sa gravité et nommée au journal")
        void remplacerParDerogation() {
            VueOccurrence occurrence = visiteDeInfA(louise, MARDI);
            aDeuxPourLouise();
            assertThat(refus(() -> remplacer.remplacer(pilote, occurrence.identifiant(), versInfB(ACCEPTE, false)))
                    .estDerogeable()).as("offerte à qui peut déroger").isTrue();
            AssignationRefusee sansMotif = refus(() -> remplacer.remplacer(pilote, occurrence.identifiant(),
                    parDerogation(null)));
            assertThat(sansMotif.estBloquee()).as("une dérogation sans motif ne lève rien").isTrue();
            assertThat(sansMotif.estDerogeable()).isTrue();

            VueAssignation faite = remplacer.remplacer(pilote, occurrence.identifiant(), parDerogation(ACCEPTE));

            assertThat(faite.avertissementsAcceptes()).extracting(conflit -> conflit.nature(),
                    conflit -> conflit.gravite()).contains(org.assertj.core.groups.Tuple.tuple(
                    "DEUX_INTERVENANTS_REQUIS", "BLOCAGE"));
            assertThat(faite.precisionAuJournal()).startsWith("Dérogation, conflits levés : inf.b ");
            assertThat(lire(occurrence.identifiant()).o().participants()).singleElement().satisfies(participant -> {
                assertThat(participant.intervenant()).isEqualTo("inf.b");
                assertThat(participant.estUneDerogation()).isTrue();
                assertThat(participant.motifDAcceptation()).isEqualTo(ACCEPTE);
            });
        }

        @Test
        @DisplayName("US-585 : sans la permission de déroger, le remplacement bloqué tient même demandé et motivé")
        void remplacerSansPermissionDeDeroger() {
            VueOccurrence occurrence = visiteDeInfA(louise, MARDI);
            aDeuxPourLouise();
            AssignationRefusee blocage = refus(() -> remplacer.remplacer(sansDerogation, occurrence.identifiant(),
                    parDerogation(ACCEPTE)));
            assertThat(blocage.estBloquee()).isTrue();
            assertThat(blocage.estDerogeable()).isFalse();
            assertThat(lire(occurrence.identifiant()).o().intervenants()).containsExactly("inf.a");
        }

        @Test
        @DisplayName("US-585 : au transfert, l'aperçu offre la dérogation; demandée, l'occurrence bloquée passe avec "
                + "ses conflits, et l'exécution motivée la consigne")
        void transfererParDerogation() {
            VueOccurrence occurrence = visiteDeInfA(louise, MARDI);
            aDeuxPourLouise();
            assertThat(transferer.apercu(pilote, transfert(null, false)).derogeable()).isTrue();
            VueApercu derogee = transferer.apercu(pilote, transfert(null, true));
            assertThat(derogee.transferables()).isEqualTo(1);
            assertThat(derogee.avertissements()).as("le conflit bloquant est à trancher").isPositive();
            assertThat(derogee.elements()).singleElement().satisfies(element -> {
                assertThat(element.transferable()).isTrue();
                assertThat(element.avertissements()).extracting(conflit -> conflit.nature())
                        .contains("DEUX_INTERVENANTS_REQUIS");
            });
            AssignationRefusee sansMotif = refus(() -> transferer.transferer(pilote, transfert(null, true)));
            assertThat(sansMotif.estBloquee()).isTrue();
            assertThat(sansMotif.estDerogeable()).isTrue();
            assertThat(lire(occurrence.identifiant()).o().intervenants()).as("rien n'est écrit")
                    .containsExactly("inf.a");

            VueTransfert fait = transferer.transferer(pilote, transfert(ACCEPTE, true));

            assertThat(fait.transferes()).isEqualTo(1);
            assertThat(lire(occurrence.identifiant()).o().participants()).singleElement().satisfies(participant -> {
                assertThat(participant.intervenant()).isEqualTo("inf.b");
                assertThat(participant.estUneDerogation()).isTrue();
            });
        }

        @Test
        @DisplayName("US-585 : sans la permission, l'aperçu n'offre rien et la dérogation demandée est refusée; sans "
                + "dérogation, l'occurrence bloquée reste en place")
        void transfererSansPermissionDeDeroger() {
            VueOccurrence occurrence = visiteDeInfA(louise, MARDI);
            aDeuxPourLouise();
            assertThat(transferer.apercu(sansDerogation, transfert(null, false)).derogeable()).isFalse();
            AssignationRefusee blocage = refus(() -> transferer.transferer(sansDerogation, transfert(ACCEPTE, true)));
            assertThat(blocage.estDerogeable()).isFalse();
            assertThatThrownBy(() -> transferer.transferer(sansDerogation, transfert(null, false)))
                    .as("sans dérogation, l'occurrence bloquée reste en place : rien ne passe")
                    .hasMessageContaining("Rien à transférer");
            assertThat(lire(occurrence.identifiant()).o().intervenants()).containsExactly("inf.a");
        }

        private CommandeRemplacement parDerogation(String motif) {
            return new CommandeRemplacement("inf.a", "inf.b", motif("ABSENCE_DE_L_INTERVENANT"), "Congé de maladie",
                    false, motif, true);
        }

        private CommandeTransfert transfert(String motifDAcceptation, boolean derogation) {
            return new CommandeTransfert("inf.a", "inf.b", null, MARDI, motif("DEPART_DE_L_INTERVENANT"), null,
                    motifDAcceptation, null, derogation);
        }
    }

    @Nested
    @DisplayName("Proposer selon le seuil du type d'absence, transfert temporaire et retour (US-584)")
    class SeuilParTypeDAbsence {

        private void absente(String intervenant, String type, LocalDateTime debut, LocalDateTime fin) {
            absences.declarer(pilote, intervenant, new GererLesAbsences.CommandeAbsence(
                    valeur(ReferentielsDesHoraires.TYPE_D_ABSENCE, type), debut, fin, null));
        }

        private CommandeTransfert temporaire(LocalDate jusquAu) {
            return new CommandeTransfert("inf.a", "inf.b", null, MARDI, motif("ABSENCE_DE_L_INTERVENANT"), null,
                    ACCEPTE, jusquAu);
        }

        private CommandeRetour retour() {
            return new CommandeRetour(motif("ABSENCE_DE_L_INTERVENANT"), "Retour de vacances", ACCEPTE);
        }

        @Test
        @DisplayName("chaque absence active, en cours ou à venir, reçoit la voie de son type, dans l'ordre")
        void propositions() {
            absente("inf.a", "MALADIE", MARDI.atTime(8, 0), MARDI.atTime(12, 0));
            absente("inf.a", "VACANCES", JEUDI.atStartOfDay(), JEUDI.plusDays(10).atStartOfDay());
            absente("inf.a", "FORMATION", LUNDI.minusDays(5).atStartOfDay(), LUNDI.minusDays(3).atStartOfDay());
            var annulee = absences.declarer(pilote, "inf.a", new GererLesAbsences.CommandeAbsence(
                    valeur(ReferentielsDesHoraires.TYPE_D_ABSENCE, "AUTRE"), MERCREDI.atTime(8, 0),
                    MERCREDI.atTime(9, 0), null));
            absences.annuler(pilote, annulee.identifiant(), "Erreur de saisie");
            List<VuePropositionDeContinuite> propositions = proposer.propositions(pilote, " inf.a ");
            assertThat(propositions).extracting(VuePropositionDeContinuite::voie)
                    .containsExactly("REAFFECTATION_A_L_OCCURRENCE", "TRANSFERT_TEMPORAIRE");
            VuePropositionDeContinuite courte = propositions.getFirst();
            assertThat(courte.type().code()).isEqualTo("MALADIE");
            assertThat(courte.jours()).isEqualTo(1);
            assertThat(courte.seuil()).isEqualTo(5);
            assertThat(courte.reaffecterDu()).isEqualTo("2026-11-24");
            assertThat(courte.transfererDu()).isNull();
            VuePropositionDeContinuite longue = propositions.getLast();
            assertThat(longue.du()).isEqualTo("2026-11-26");
            assertThat(longue.au()).isEqualTo("2026-12-05");
            assertThat(longue.transfererDu()).isEqualTo("2026-11-26");
            assertThat(longue.transfererAu()).isEqualTo("2026-12-05");
            assertThat(longue.reaffecterDu()).isNull();
            assertThat(longue.intervenant()).isEqualTo("inf.a");
            assertThat(longue.absence()).isNotBlank();
        }

        @Test
        @DisplayName("une absence finissant à minuit aujourd'hui n'a plus rien à proposer")
        void finissantAMinuit() {
            absente("inf.a", "MALADIE", LUNDI.minusDays(2).atStartOfDay(), LUNDI.atStartOfDay());
            absente("inf.a", "MALADIE", LUNDI.atStartOfDay(), LUNDI.plusDays(1).atStartOfDay());
            assertThat(proposer.propositions(pilote, "inf.a")).singleElement()
                    .satisfies(proposition -> assertThat(proposition.du()).isEqualTo("2026-11-23"));
        }

        @Test
        @DisplayName("le seuil réglé sur le type change la voie, sans développement")
        void seuilRegle() {
            absente("inf.a", "MALADIE", MARDI.atStartOfDay(), MARDI.plusDays(3).atStartOfDay());
            assertThat(proposer.propositions(pilote, "inf.a").getFirst().voie())
                    .isEqualTo("REAFFECTATION_A_L_OCCURRENCE");
            referentiels.modifierAttribut(ICI, ReferentielsDesHoraires.TYPE_D_ABSENCE,
                    valeur(ReferentielsDesHoraires.TYPE_D_ABSENCE, "MALADIE"),
                    ReferentielsDesHoraires.ATTRIBUT_SEUIL_DE_TRANSFERT, "2");
            assertThat(proposer.propositions(pilote, "inf.a").getFirst().voie()).isEqualTo("TRANSFERT_TEMPORAIRE");
        }

        @Test
        @DisplayName("refus par défaut, intervenant inconnu ou hors des équipes")
        void refus() {
            assertThatThrownBy(() -> proposer.propositions(infA, "inf.a")).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> proposer.propositions(pilote, "inconnu")).hasMessageContaining("introuvable");
            assertThatThrownBy(() -> proposer.propositions(piloteDeNuit, "inf.a")).isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("le transfert temporaire ne déplace que sa période, et l'aperçu dit son dernier jour")
        void temporaireBorne() {
            VueOccurrence mardi = visiteDeInfA(louise, MARDI);
            VueOccurrence jeudi = visiteDeInfA(louise, JEUDI);
            VueApercu apercu = transferer.apercu(pilote, temporaire(MERCREDI));
            assertThat(apercu.jusquAu()).isEqualTo("2026-11-25");
            assertThat(apercu.elements()).extracting(VueElement::identifiant).containsExactly(mardi.identifiant());
            VueTransfert fait = transferer.transferer(pilote, temporaire(MERCREDI));
            assertThat(fait.jusquAu()).isEqualTo("2026-11-25");
            assertThat(fait.retourDe()).isNull();
            assertThat(fait.rendu()).isFalse();
            assertThat(depot.occurrences.get(UUID.fromString(jeudi.identifiant())).intervenants())
                    .containsExactly("inf.a");
            assertThatThrownBy(() -> transferer.apercu(pilote, temporaire(LUNDI))).hasMessageContaining("au plus tôt");
        }

        @Test
        @DisplayName("le retour rend les tâches passées, une fois; les occurrences restent à qui les a reçues")
        void retourDUnTemporaire() {
            visiteDeInfA(louise, MARDI);
            ElementDeCharge tache = new ElementDeCharge(NatureDeCharge.TACHE, UUID.randomUUID(), Optional.of(louise),
                    "Rappeler Louise", Optional.empty());
            ElementDeCharge propre = new ElementDeCharge(NatureDeCharge.TACHE, UUID.randomUUID(), Optional.of(paul),
                    "Tâche d'inf.b", Optional.empty());
            taches.elements.add(tache);
            VueTransfert fait = transferer.transferer(pilote, temporaire(MARDI));
            taches.elements.add(propre);
            int ouvertes = transaction.ouvertes;
            VueTransfert rendu = transferer.rendre(pilote, fait.identifiant(), retour());
            assertThat(transaction.ouvertes).isEqualTo(ouvertes + 1);
            assertThat(rendu.retourDe()).isEqualTo(fait.identifiant());
            assertThat(rendu.sortant()).isEqualTo("inf.b");
            assertThat(rendu.entrant()).isEqualTo("inf.a");
            assertThat(rendu.dateDEffet()).isEqualTo("2026-11-23");
            assertThat(rendu.elements()).extracting(VueElement::libelle).containsExactly("Rappeler Louise");
            assertThat(taches.transferes).last().asString().contains("→ inf.a");
            assertThat(transferer.transferts(pilote, null)).filteredOn(lu -> lu.identifiant().equals(fait.identifiant()))
                    .singleElement().satisfies(lu -> assertThat(lu.rendu()).isTrue());
            assertThatThrownBy(() -> transferer.rendre(pilote, fait.identifiant(), retour()))
                    .hasMessageContaining("déjà rendu");
            assertThatThrownBy(() -> transferer.rendre(pilote, rendu.identifiant(), retour()))
                    .hasMessageContaining("temporaire");
        }

        @Test
        @DisplayName("le retour exige un motif, un transfert connu, temporaire, et le droit")
        void retourRefuse() {
            visiteDeInfA(louise, MARDI);
            VueTransfert sansTerme = transferer.transferer(pilote, temporaire(null));
            assertThatThrownBy(() -> transferer.rendre(pilote, sansTerme.identifiant(), retour()))
                    .hasMessageContaining("temporaire");
            assertThatThrownBy(() -> transferer.rendre(pilote, sansTerme.identifiant(), null))
                    .hasMessageContaining("motif");
            assertThatThrownBy(() -> transferer.rendre(pilote, UUID.randomUUID().toString(), retour()))
                    .hasMessageContaining("introuvable");
            assertThatThrownBy(() -> transferer.rendre(pilote, "pas-un-identifiant", retour()))
                    .hasMessageContaining("introuvable");
            assertThatThrownBy(() -> transferer.rendre(infA, sansTerme.identifiant(), retour()))
                    .isInstanceOf(AccesRefuse.class);
        }
    }
}
