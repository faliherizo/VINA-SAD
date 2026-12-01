package ca.vinaitsolution.telesoin.application.bdd.planification;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.HorairesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PlanificationEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PorteesDEssai;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.doubles.RoutesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.SocleOrganisationnelEnMemoire;
import ca.vinaitsolution.telesoin.application.horaire.CalculerLesDisponibilites;
import ca.vinaitsolution.telesoin.application.horaire.GererLesHoraires;
import ca.vinaitsolution.telesoin.application.horaire.SourcesDesHoraires;
import ca.vinaitsolution.telesoin.application.planification.PlanifierLesInterventions;
import ca.vinaitsolution.telesoin.application.planification.PlanifierLesRoutes;
import ca.vinaitsolution.telesoin.application.planification.ReconstituerLesTraces;
import ca.vinaitsolution.telesoin.application.planification.SourcesDeLaPlanification;
import ca.vinaitsolution.telesoin.application.tournee.TelechargerLaTournee;
import ca.vinaitsolution.telesoin.application.tournee.VuesDeLaTournee.VueArret;
import ca.vinaitsolution.telesoin.application.tournee.VuesDeLaTournee.VuePaquet;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.PointDeService;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.planification.RattachementsDeLUsager;
import ca.vinaitsolution.telesoin.domain.planification.ReferentielsDeLaPlanification;
import ca.vinaitsolution.telesoin.domain.planification.RegleDesConflits;
import ca.vinaitsolution.telesoin.domain.route.AdresseNormalisee;
import ca.vinaitsolution.telesoin.domain.route.Coordonnees;
import ca.vinaitsolution.telesoin.domain.route.TraceDeRoute;
import ca.vinaitsolution.telesoin.domain.tournee.ListesDeSaisie;
import ca.vinaitsolution.telesoin.domain.tournee.OccurrencesDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.ReglesDeLaTournee;
import ca.vinaitsolution.telesoin.domain.tournee.TrajetDeTournee;
import ca.vinaitsolution.telesoin.domain.tournee.VisiteDeTournee;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Étapes de « Le tracé des routes est conservé avec le plan, et la tournée l'emporte pour la carte » (US-456,
 * critères 6.3, 6.4, 6.6; ADR-0104), sur les doubles en mémoire — dont le moteur d'itinéraires à vol d'oiseau, qui
 * tient le contrat d'OSRM. Aujourd'hui : lundi 23 novembre 2026, 10 h à Toronto.
 */
public class EtapesDuTraceDesRoutes {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    private static final Instant MAINTENANT = Instant.parse("2026-11-23T15:00:00Z");
    private static final LocalDate LUNDI = LocalDate.of(2026, 11, 23);
    private static final LocalDate MARDI = LUNDI.plusDays(1);
    private static final String CLSC = "165, rue des Gouverneurs, Rimouski";
    private static final Map<String, Coordonnees> LIEUX = Map.of(
            "CLSC", new Coordonnees(48.4489, -68.5230),
            "12, rue des Érables", new Coordonnees(48.4300, -68.5400),
            "150, avenue Rouleau", new Coordonnees(48.4430, -68.5150));
    private static final Pattern GUILLEMETS = Pattern.compile("\"([^\"]*)\"");
    private static final UUID CHEZ_LOUISE = new UUID(9, 1);
    private static final UUID REUNION = new UUID(9, 2);
    private static final UUID CHEZ_PAUL = new UUID(9, 3);

    private final ContexteAutorisation pilote = new ContexteAutorisation("pilote", ICI, Set.of(),
            Set.of(Role.ROLE_TS_PILOTAGE));
    private final RoutesEnMemoire.Plans plans = new RoutesEnMemoire.Plans();
    private final RoutesEnMemoire.Itineraires itineraires = new RoutesEnMemoire.Itineraires();
    private final Map<String, UUID> visites = new LinkedHashMap<>();
    private ReferentielsDEssai referentiels;
    private PlanifierLesInterventions planifier;
    private PlanifierLesRoutes router;
    private UUID sad;
    private IdentifiantUsager louise;
    private PlanifierLesRoutes.VuePlan plan;
    private SourcesDeLaPlanification sources;
    private final RoutesEnMemoire.Lieux lieux = new RoutesEnMemoire.Lieux();
    private final RoutesEnMemoire.Traces traces = new RoutesEnMemoire.Traces(plans);
    private ReconstituerLesTraces.VueBilan bilan;
    private RuntimeException refus;
    private final Map<UUID, String> nomsDesVisites = new LinkedHashMap<>(Map.of(CHEZ_LOUISE, "Louise",
            REUNION, "réunion", CHEZ_PAUL, "Paul"));
    private final List<TrajetDeTournee.Arret> arretsDuJour = new ArrayList<>();
    private boolean paulAnnule;
    private VuePaquet paquet;

    @Etantdonné("inf.a part du CLSC de Rimouski mardi, avec une visite au 12, rue des Érables")
    public void equipe() {
        DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
        referentiels = new ReferentielsDEssai();
        sad = UUID.randomUUID();
        organisation.enregistrerPointDeService(new PointDeService("UNITE-1", ICI, "RIMOUSKI", "CLSC de Rimouski",
                CLSC));
        organisation.enregistrerEquipe(Equipe.constituer(new IdentifiantEquipe(sad), ICI, "UNITE-1", "Équipe SAD",
                Set.of("inf.a", "pilote")));
        AtomicLong compteur = new AtomicLong();
        Clock horloge = Clock.fixed(MAINTENANT, TORONTO);
        SourcesDesHoraires horaires = new SourcesDesHoraires(new HorairesEnMemoire.Horaires(),
                new HorairesEnMemoire.Exceptions(), new HorairesEnMemoire.Absences(), organisation,
                new SocleOrganisationnelEnMemoire.Ports(), referentiels.consultation(), etablissement -> horloge,
                () -> new UUID(0xD1, compteur.incrementAndGet()));
        new GererLesHoraires(horaires).fixerLHoraire(pilote, "inf.a", new GererLesHoraires.CommandeHoraire(LUNDI,
                List.of(new GererLesHoraires.CommandeQuart(DayOfWeek.TUESDAY, LocalTime.of(8, 0), LocalTime.of(16, 0),
                        List.of())), List.of()));
        DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
        Usager inscrite = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREL48031212"),
                "Tremblay", "Louise", LocalDate.of(1948, 3, 12), null, null), SourceUsager.SAISIE_MANUELLE,
                MAINTENANT, "agent");
        usagers.enregistrer(inscrite);
        louise = inscrite.identifiant();
        sources = new SourcesDeLaPlanification(new PlanificationEnMemoire.Interventions(),
                new PlanificationEnMemoire.Competences(), organisation, referentiels.consultation(),
                etablissement -> horloge, () -> new UUID(0xD2, compteur.incrementAndGet()),
                new SourcesDeLaPlanification.Controles(new CalculerLesDisponibilites(horaires),
                        (contexte, intervenant, permission) -> true, etablissement -> RegleDesConflits.parDefaut(),
                        (contexte, lesUsagers) -> Map.of()),
                new SourcesDeLaPlanification.Dossiers(usagers,
                        PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(), horloge), aucunRattachement(),
                        (contexte, lesUsagers) -> Map.of(), (contexte, vise, jour) -> java.util.Optional.empty()));
        planifier = new PlanifierLesInterventions(sources);
        router = new PlanifierLesRoutes(sources, new PlanifierLesRoutes.Moteurs(this::geocoder, itineraires,
                RoutesEnMemoire::glouton, itineraires), new PlanifierLesRoutes.Registres(lieux,
                plans, new SocleOrganisationnelEnMemoire.Ports()),
                ca.vinaitsolution.telesoin.application.doubles.NotificationsEnMemoire.ecriture(
                        new ca.vinaitsolution.telesoin.application.doubles.NotificationsEnMemoire.Boite()));
        visite("12, rue des Érables", LocalTime.of(9, 0));
    }

    private Optional<Coordonnees> geocoder(String adresse) {
        String cle = new AdresseNormalisee(adresse).valeur();
        if (cle.equals(new AdresseNormalisee(CLSC).valeur())) {
            return Optional.of(LIEUX.get("CLSC"));
        }
        return LIEUX.entrySet().stream().filter(lieu -> new AdresseNormalisee(lieu.getKey()).valeur().equals(cle))
                .map(Map.Entry::getValue).findFirst();
    }

    private static RattachementsDeLUsager aucunRattachement() {
        return new RattachementsDeLUsager() {
            @Override
            public boolean demandeDe(ContexteAutorisation contexte, UUID demande, IdentifiantUsager usager) {
                return false;
            }

            @Override
            public boolean planDe(ContexteAutorisation contexte, UUID plan, IdentifiantUsager usager) {
                return false;
            }
        };
    }

    private void visite(String lieu, LocalTime debut) {
        visites.put(lieu, UUID.fromString(planifier.planifier(pilote, new PlanifierLesInterventions.CommandeIntervention(
                sad, louise.valeur(), referentiels.valeur(ICI, ReferentielsDeLOrganisation.SERVICE_OFFERT,
                "SOINS_INFIRMIERS"), referentiels.valeur(ICI, ReferentielsDeLaPlanification.MODE, "VISITE_A_DOMICILE"),
                referentiels.valeur(ICI, ReferentielsDeLaPlanification.PRIORITE, "REGULIERE"), lieu, 45, debut,
                LocalTime.of(14, 0), MARDI, null, List.of(), null, null)).occurrences().getFirst().identifiant()));
    }

    @Etantdonné("une seconde visite mardi au 150, avenue Rouleau")
    public void secondeVisite() {
        visite("150, avenue Rouleau", LocalTime.of(10, 0));
    }

    @Quand("le pilotage trace les routes de mardi")
    @Etantdonné("le pilotage a tracé les routes de mardi")
    public void tracer() {
        plan = router.optimiser(pilote, sad, MARDI, null);
    }

    @Quand("le pilotage relit les routes tracées de mardi")
    public void relire() {
        plan = router.plan(pilote, sad, MARDI).orElseThrow();
    }

    @Quand("le répartiteur met la visite de l'avenue Rouleau en premier dans la route de inf.a")
    public void reordonner() {
        plan = router.modifier(pilote, sad, MARDI, "inf.a", List.of(visites.get("150, avenue Rouleau"),
                visites.get("12, rue des Érables")), "Accès plus simple le matin");
    }

    @Alors("^le tracé de la route de inf\\.a passe par (.+)$")
    public void passePar(String lieux) {
        List<Coordonnees> attendus = new ArrayList<>();
        Matcher guillemets = GUILLEMETS.matcher(lieux);
        while (guillemets.find()) {
            attendus.add(LIEUX.get(guillemets.group(1)));
        }
        String trace = plan.routes().stream().filter(route -> route.intervenant().equals("inf.a")).findFirst()
                .orElseThrow().trace();
        assertThat(ca.vinaitsolution.telesoin.domain.route.Polyligne.decoder(trace)).containsExactlyElementsOf(attendus);
    }

    @Alors("ce tracé est gardé avec la version {int} du plan")
    public void garde(int numero) {
        assertThat(plans.versions.getLast().numero()).isEqualTo(numero);
        assertThat(plans.versions.getLast().plan().routes().getFirst().trace().map(TraceDeRoute::polyligne))
                .contains(plan.routes().getFirst().trace());
    }

    @Alors("le moteur d'itinéraires n'a tracé qu'une route")
    public void uneSeuleDemande() {
        assertThat(itineraires.tracesDemandes).hasSize(1);
    }

    private static TrajetDeTournee.Arret arret(UUID occurrence, double latitude) {
        return new TrajetDeTournee.Arret(occurrence, new TrajetDeTournee.Position(latitude, -68.53));
    }

    @Etantdonné("la route du jour de l'intervenante passe chez Louise puis à la réunion d'équipe, tracé compris")
    public void routeDuJour() {
        arretsDuJour.add(arret(CHEZ_LOUISE, 48.43));
        arretsDuJour.add(arret(REUNION, 48.44));
    }

    @Etantdonné("la route passe aussi chez Paul, dont la visite est annulée")
    public void paulAnnule() {
        arretsDuJour.add(arret(CHEZ_PAUL, 48.45));
        paulAnnule = true;
    }

    @Quand("l'intervenante télécharge sa tournée et sa route du jour")
    public void telecharger() {
        CalendrierDesEtablissements calendrier = etablissement -> Clock.fixed(MAINTENANT, TORONTO);
        List<VisiteDeTournee> duJour = new ArrayList<>(List.of(visiteDuJour(CHEZ_LOUISE, false),
                visiteDuJour(REUNION, false)));
        if (paulAnnule) {
            duJour.add(visiteDuJour(CHEZ_PAUL, true));
        }
        TrajetDeTournee trajet = new TrajetDeTournee(new TrajetDeTournee.Position(48.4489, -68.523), arretsDuJour,
                Optional.of("_p~iF~ps|U_ulLnnqC"));
        OccurrencesDeTerrain occurrences = new OccurrencesDeTerrain() {
            @Override
            public Optional<IdentifiantUsager> usagerDe(ContexteAutorisation contexte, UUID occurrence) {
                return Optional.empty();
            }

            @Override
            public int versionDuService(ContexteAutorisation contexte, UUID occurrence) {
                return 0;
            }
        };
        paquet = new TelechargerLaTournee(new TelechargerLaTournee.Lectures((contexte, du, au) -> duJour,
                (contexte, usagers) -> Map.of(), occurrences, contexte -> new ListesDeSaisie(List.of(), List.of(),
                List.of()), (contexte, jour) -> Optional.of(trajet)), calendrier,
                etablissement -> ReglesDeLaTournee.parDefaut())
                .telecharger(new ContexteAutorisation("inf.a", ICI, Set.of(), Set.of(Role.ROLE_TS_INTERVENANT),
                        Set.of("terrain.tournee.consulter")));
    }

    private static VisiteDeTournee visiteDuJour(UUID occurrence, boolean annulee) {
        return new VisiteDeTournee(occurrence, LUNDI, new VisiteDeTournee.Horaire("09:00", "10:00"),
                new VisiteDeTournee.Prestation("Domicile", "Soins infirmiers", "Domicile"), Optional.empty(), annulee);
    }

    @Alors("la carte de la tournée numérote {string} {int} et {string} {int}")
    public void numerote(String premiere, int rangPremiere, String seconde, int rangSeconde) {
        assertThat(paquet.trajet().arrets()).extracting(arret -> nomsDesVisites.get(UUID.fromString(arret.occurrence())),
                VueArret::rang).containsExactly(org.assertj.core.groups.Tuple.tuple(premiere, rangPremiere),
                org.assertj.core.groups.Tuple.tuple(seconde, rangSeconde));
    }

    @Alors("la carte de la tournée ne montre pas {string}")
    public void neMontrePas(String nom) {
        assertThat(paquet.trajet().arrets()).extracting(arret -> nomsDesVisites.get(UUID.fromString(arret.occurrence())))
                .doesNotContain(nom);
    }

    @Alors("la tournée emporte le tracé")
    public void emporteLeTrace() {
        assertThat(paquet.trajet().trace()).isEqualTo("_p~iF~ps|U_ulLnnqC");
    }

    @Alors("la tournée n'emporte pas le tracé")
    public void nEmportePasLeTrace() {
        assertThat(paquet.trajet().trace()).isNull();
    }

    // US-539 (critère 6.3, ADR-0144) : reprise des tracés manquants des plans antérieurs au tracé.

    @Etantdonné("le plan de mardi a été établi avant le tracé des routes")
    @Etantdonné("un second plan de mardi a été établi avant le tracé des routes")
    public void planAnterieurAuTrace() {
        new PlanifierLesRoutes(sources, new PlanifierLesRoutes.Moteurs(this::geocoder, itineraires,
                RoutesEnMemoire::glouton, passages -> Optional.empty()), new PlanifierLesRoutes.Registres(lieux, plans,
                new SocleOrganisationnelEnMemoire.Ports()),
                ca.vinaitsolution.telesoin.application.doubles.NotificationsEnMemoire.ecriture(
                        new ca.vinaitsolution.telesoin.application.doubles.NotificationsEnMemoire.Boite()))
                .optimiser(pilote, sad, MARDI, null);
    }

    private ReconstituerLesTraces reprise(ReconstituerLesTraces.ServiceDItineraires service, int lot) {
        return new ReconstituerLesTraces(sources, new ReconstituerLesTraces.Registres(traces, lieux,
                new SocleOrganisationnelEnMemoire.Ports(), new DepotsEnMemoire.Etablissements()), service,
                new ca.vinaitsolution.telesoin.domain.route.TailleDeLot(lot));
    }

    private final ContexteAutorisation exploitation = new ContexteAutorisation("exploitation", ICI, Set.of(),
            Set.of(), Set.of(ReconstituerLesTraces.PERMISSION));

    @Quand("l'exploitation reprend les tracés manquants")
    @Etantdonné("l'exploitation a repris les tracés manquants")
    public void reprendre() {
        bilan = reprise(ReconstituerLesTraces.ServiceDItineraires.de(itineraires), 100).reconstituer(exploitation);
    }

    @Quand("l'exploitation reprend les tracés manquants par lots de 1")
    public void reprendreParLotsDeUn() {
        bilan = reprise(ReconstituerLesTraces.ServiceDItineraires.de(itineraires), 1).reconstituer(exploitation);
    }

    @Quand("l'exploitation reprend les tracés manquants sans service d'itinéraires configuré")
    public void reprendreSansService() {
        bilan = reprise(ReconstituerLesTraces.ServiceDItineraires.absent(), 100).reconstituer(exploitation);
    }

    @Quand("l'exploitation reprend les tracés manquants alors que le service d'itinéraires ne répond pas")
    public void reprendreServiceEnDefaut() {
        bilan = reprise(ReconstituerLesTraces.ServiceDItineraires.de(passages -> {
            throw new IllegalStateException("Le moteur d'itinéraires ne répond pas.");
        }), 100).reconstituer(exploitation);
    }

    @Quand("le pilotage, sans la permission de reprise, tente de reprendre les tracés")
    public void reprendreSansPermission() {
        try {
            reprise(ReconstituerLesTraces.ServiceDItineraires.de(itineraires), 100).reconstituer(pilote);
        } catch (RuntimeException refuse) {
            refus = refuse;
        }
    }

    @Alors("le bilan de la reprise est {string} avec {int} tracé\\(s) reconstitué\\(s)")
    public void bilan(String statut, int reconstitues) {
        assertThat(bilan.statut()).isEqualTo(statut);
        assertThat(bilan.reconstituees()).isEqualTo(reconstitues);
    }

    @Alors("le plan de mardi montre le tracé de inf.a, reconstitué à l'instant de la reprise")
    public void traceReconstitue() {
        PlanifierLesRoutes.VueRoute route = router.plan(pilote, sad, MARDI).orElseThrow().routes().getFirst();
        assertThat(route.intervenant()).isEqualTo("inf.a");
        assertThat(ca.vinaitsolution.telesoin.domain.route.Polyligne.decoder(route.trace())).containsExactly(
                LIEUX.get("CLSC"), LIEUX.get("12, rue des Érables"), LIEUX.get("CLSC"));
        assertThat(route.traceReconstitueLe()).isEqualTo(MAINTENANT.toString());
    }

    @Alors("la version 1 du plan est restée telle qu'elle a été planifiée")
    public void versionInchangee() {
        assertThat(plans.versions).singleElement().satisfies(version -> {
            assertThat(version.numero()).isEqualTo(1);
            assertThat(version.plan().routes()).allSatisfy(route -> assertThat(route.trace()).isEmpty());
        });
    }

    @Alors("aucun tracé n'est consigné")
    public void rienDeConsigne() {
        assertThat(traces.consignees).isEmpty();
    }

    @Alors("le passage est journalisé")
    public void journalise() {
        assertThat(traces.journal).singleElement().satisfies(passage ->
                assertThat(passage.par()).isEqualTo("exploitation"));
    }

    @Alors("la reprise est refusée")
    public void refusee() {
        assertThat(refus).isInstanceOf(ca.vinaitsolution.telesoin.domain.partage.AccesRefuse.class);
        assertThat(traces.journal).isEmpty();
    }
}
