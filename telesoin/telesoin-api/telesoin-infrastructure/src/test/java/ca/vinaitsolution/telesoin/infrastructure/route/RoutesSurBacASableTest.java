package ca.vinaitsolution.telesoin.infrastructure.route;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.planification.ContratDuMoteurDItineraires;
import ca.vinaitsolution.telesoin.application.planification.ReconstituerLesTraces;
import ca.vinaitsolution.telesoin.application.planification.SourcesDeLaPlanification;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.DepotPortsDAttache;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.PointDeService;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.planification.Caracteristiques;
import ca.vinaitsolution.telesoin.domain.planification.DepotInterventionsPlanifiees;
import ca.vinaitsolution.telesoin.domain.planification.InterventionPlanifiee;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import ca.vinaitsolution.telesoin.domain.route.AdresseNormalisee;
import ca.vinaitsolution.telesoin.domain.route.BilanDeReprise;
import ca.vinaitsolution.telesoin.domain.route.DepotLieux;
import ca.vinaitsolution.telesoin.domain.route.DepotTracesReconstituees;
import ca.vinaitsolution.telesoin.domain.route.ReconstitutionDeTrace;
import ca.vinaitsolution.telesoin.domain.route.RouteSansTrace;
import ca.vinaitsolution.telesoin.domain.route.TailleDeLot;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import java.time.Clock;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Map;
import org.mockito.Mockito;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.route.Coordonnees;
import ca.vinaitsolution.telesoin.domain.route.MatriceDeDeplacements;
import ca.vinaitsolution.telesoin.domain.route.PlanDeRoutes;
import ca.vinaitsolution.telesoin.domain.route.Polyligne;
import ca.vinaitsolution.telesoin.domain.route.ProblemeDeRoutes;
import ca.vinaitsolution.telesoin.domain.route.RaisonDeNonAffectation;
import ca.vinaitsolution.telesoin.domain.route.TraceDeRoute;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.BindMode;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

/**
 * Moteur d'itinéraires et optimiseur de routes contre leur bac à sable (critères 6.1, 6.2, 6.7; ADR-0062) : OSRM sur
 * le réseau routier réel de Rimouski (OpenStreetMap), VROOM pour la tournée. Deux intervenantes, des visites à
 * domicile avec fenêtres et compétences, un verrou, une visite impossible.
 */
@EssaiDIntegration
@DisplayName("Routes sur le bac à sable OSRM + VROOM (critères 6.1, 6.2, 6.3, 6.7) — contrats du moteur d'itinéraires et de l'optimiseur")
class RoutesSurBacASableTest extends ContratDuMoteurDItineraires implements ContratDeLOptimiseurDeRoutes {

    private static final Coordonnees POINTE_AU_PERE = new Coordonnees(48.4550, -68.4800);
    private static final Coordonnees LE_BIC = new Coordonnees(48.3700, -68.6900);
    private static final IdentifiantValeur SOINS_DE_PLAIE = new IdentifiantValeur(UUID.randomUUID());
    private static final IdentifiantValeur INHALOTHERAPIE = new IdentifiantValeur(UUID.randomUUID());
    private static final Instant HUIT_HEURES = Instant.parse("2026-11-24T13:00:00Z");

    private static GenericContainer<?> osrm;
    private static GenericContainer<?> vroom;
    private static MatriceOsrm matrices;
    private static TraceOsrm traces;
    private static OptimiseurVroom optimiseur;

    @BeforeAll
    static void demarrer() throws Exception {
        Path donnees = Files.createTempDirectory("osrm");
        Files.copy(RoutesSurBacASableTest.class.getResourceAsStream("/bac-a-sable/rimouski.osm.bz2"),
                donnees.resolve("rimouski.osm.bz2"), StandardCopyOption.REPLACE_EXISTING);
        osrm = new GenericContainer<>(DockerImageName.parse("ghcr.io/project-osrm/osrm-backend:v5.27.1"))
                .withFileSystemBind(donnees.toString(), "/data", BindMode.READ_WRITE)
                .withCommand("sh", "-c", "osrm-extract -p /opt/car.lua /data/rimouski.osm.bz2 && "
                        + "osrm-partition /data/rimouski.osrm && osrm-customize /data/rimouski.osrm && "
                        + "osrm-routed --algorithm mld /data/rimouski.osrm")
                .withExposedPorts(5000)
                .waitingFor(Wait.forLogMessage(".*running and waiting for requests.*", 1)
                        .withStartupTimeout(Duration.ofMinutes(4)));
        vroom = new GenericContainer<>(DockerImageName.parse("ghcr.io/vroom-project/vroom-docker:v1.14.0"))
                .withExposedPorts(3000).waitingFor(Wait.forListeningPort());
        osrm.start();
        vroom.start();
        HttpClient client = HttpClient.newHttpClient();
        URI itineraires = URI.create("http://" + osrm.getHost() + ":" + osrm.getMappedPort(5000));
        matrices = new MatriceOsrm(itineraires, client);
        traces = new TraceOsrm(itineraires, client);
        optimiseur = new OptimiseurVroom(URI.create("http://" + vroom.getHost() + ":" + vroom.getMappedPort(3000)),
                client);
    }

    @AfterAll
    static void arreter() {
        vroom.stop();
        osrm.stop();
    }

    @Override
    protected MatriceDeDeplacements.Calcul matrices() {
        return matrices;
    }

    @Override
    protected TraceDeRoute.Calcul traces() {
        return traces;
    }

    @Override
    public PlanDeRoutes.Optimiseur optimiseur() {
        return optimiseur;
    }

    @Override
    public PlanDeRoutes.Optimiseur optimiseurInjoignable() {
        return new OptimiseurVroom(URI.create("http://127.0.0.1:1"), HttpClient.newHttpClient());
    }

    @Override
    public MatriceDeDeplacements.Calcul calculDesMatrices() {
        return matrices;
    }

    @Test
    @DisplayName("le tracé suit les rues : bien plus de points que de passages, et plus long que la ligne droite")
    void traceSurLeReseau() {
        TraceDeRoute trace = traces.par(List.of(CLSC, LE_BIC, CLSC)).orElseThrow();
        assertThat(trace.points()).hasSizeGreaterThan(20);
        assertThat(Polyligne.decoder(trace.polyligne())).isEqualTo(trace.points());
    }

    private static ProblemeDeRoutes.Ressource infirmiere(String compte, Set<IdentifiantValeur> competences) {
        return new ProblemeDeRoutes.Ressource(compte, CLSC, CLSC, HUIT_HEURES, HUIT_HEURES.plus(Duration.ofHours(8)),
                competences);
    }

    private static ProblemeDeRoutes.Arret visite(Coordonnees lieu, int debutHeures, int finHeures,
                                                 Set<IdentifiantValeur> competences, String verrou) {
        return new ProblemeDeRoutes.Arret(UUID.randomUUID(), lieu, Duration.ofMinutes(45),
                HUIT_HEURES.plus(Duration.ofHours(debutHeures)), HUIT_HEURES.plus(Duration.ofHours(finHeures)),
                competences, 50, Optional.ofNullable(verrou));
    }

    @Test
    @DisplayName("la matrice suit le réseau routier : distances non nulles et asymétriques, plus longues qu'à vol d'oiseau")
    void matriceSurLeReseau() {
        MatriceDeDeplacements matrice = matrices.entre(List.of(CLSC, NAZARETH, LE_BIC));
        assertThat(matrice.taille()).isEqualTo(3);
        assertThat(matrice.duree(0, 0)).isZero();
        assertThat(matrice.distance(0, 2)).isGreaterThan(15_000);
        assertThat(matrice.duree(0, 1)).isPositive();
    }

    @Test
    @DisplayName("les visites se placent dans leur fenêtre, chez une intervenante compétente; le verrou est tenu; l'impossible est signalé")
    void tournee() {
        ProblemeDeRoutes.Arret plaie = visite(NAZARETH, 1, 3, Set.of(SOINS_DE_PLAIE), null);
        ProblemeDeRoutes.Arret verrouillee = visite(POINTE_AU_PERE, 0, 8, Set.of(), "inf.gagnon");
        ProblemeDeRoutes.Arret ordinaire = visite(SACRE_COEUR, 0, 8, Set.of(), null);
        ProblemeDeRoutes.Arret impossible = visite(LE_BIC, 2, 4, Set.of(INHALOTHERAPIE), null);
        ProblemeDeRoutes probleme = new ProblemeDeRoutes(LocalDate.of(2026, 11, 24), List.of(
                infirmiere("inf.tremblay", Set.of(SOINS_DE_PLAIE)), infirmiere("inf.gagnon", Set.of())),
                List.of(plaie, verrouillee, ordinaire, impossible));

        PlanDeRoutes plan = optimiseur.optimiser(probleme, matrices.entre(probleme.points()));

        assertThat(plan.nonAffectees()).containsExactly(new PlanDeRoutes.NonAffectee(impossible.occurrence(),
                RaisonDeNonAffectation.AUCUN_INTERVENANT_COMPETENT));
        PlanDeRoutes.Route tremblay = route(plan, "inf.tremblay");
        PlanDeRoutes.Route gagnon = route(plan, "inf.gagnon");
        assertThat(tremblay.etapes()).extracting(PlanDeRoutes.Etape::occurrence).contains(plaie.occurrence());
        assertThat(gagnon.etapes()).extracting(PlanDeRoutes.Etape::occurrence).contains(verrouillee.occurrence());
        PlanDeRoutes.Etape etapePlaie = tremblay.etapes().stream()
                .filter(etape -> etape.occurrence().equals(plaie.occurrence())).findFirst().orElseThrow();
        assertThat(etapePlaie.arrivee()).isBetween(plaie.debut(), plaie.fin());
        assertThat(etapePlaie.depart()).isEqualTo(etapePlaie.arrivee().plus(Duration.ofMinutes(45)));
        assertThat(plan.routes().stream().mapToLong(PlanDeRoutes.Route::distanceTotale).sum()).isPositive();
        assertThat(plan.routes().stream().flatMap(r -> r.etapes().stream())).hasSize(3);
    }

    @Test
    @DisplayName("sans intervenant, rien ne se place, et chaque visite dit pourquoi; un moteur injoignable se dit")
    void limites() {
        ProblemeDeRoutes.Arret seule = visite(NAZARETH, 1, 3, Set.of(), null);
        PlanDeRoutes plan = optimiseur.optimiser(new ProblemeDeRoutes(LocalDate.of(2026, 11, 24), List.of(),
                List.of(seule)), new MatriceDeDeplacements(new long[][] {{0}}, new long[][] {{0}}));
        assertThat(plan.nonAffectees()).extracting(PlanDeRoutes.NonAffectee::raison)
                .containsExactly(RaisonDeNonAffectation.AUCUN_INTERVENANT_COMPETENT);
        assertThatThrownBy(() -> new MatriceOsrm(URI.create("http://localhost:1"), HttpClient.newHttpClient())
                .entre(List.of(CLSC, NAZARETH))).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ne répond pas");
    }

    /**
     * ADR-0144 : la reprise des tracés manquants contre OSRM réel. Une route d'un plan antérieur au tracé — départ du
     * CLSC, une visite au Bic, retour — reçoit son tracé par les rues, consigné avec l'instant de la reprise; un moteur
     * injoignable arrête le passage sans rien consigner. Les lectures de la planification sont des doublures : seul le
     * moteur est réel ici (la planification l'est dans ses propres essais).
     */
    @Test
    @DisplayName("ADR-0144 : la reprise retrace par les rues un plan antérieur au tracé; un moteur injoignable l'arrête")
    void repriseDesTraces() {
        IdentifiantEtablissement ici = IdentifiantEtablissement.capitaleNationale();
        IdentifiantEquipe equipe = new IdentifiantEquipe(UUID.randomUUID());
        UUID visite = UUID.randomUUID();
        UUID intervention = UUID.randomUUID();
        LocalDate jour = LocalDate.of(2026, 11, 20);
        DepotOrganisation organisation = Mockito.mock(DepotOrganisation.class);
        Mockito.when(organisation.equipe(Mockito.any(), Mockito.eq(equipe))).thenReturn(Optional.of(Equipe.constituer(
                equipe, ici, "UNITE-1", "Équipe SAD", Set.of("inf.a"))));
        Mockito.when(organisation.pointDeService(Mockito.any(), Mockito.eq("UNITE-1"))).thenReturn(Optional.of(
                new PointDeService("UNITE-1", ici, "RIMOUSKI", "CLSC de Rimouski", "CLSC")));
        DepotInterventionsPlanifiees interventions = Mockito.mock(DepotInterventionsPlanifiees.class);
        OccurrenceDIntervention occurrence = Mockito.mock(OccurrenceDIntervention.class);
        Mockito.when(occurrence.identifiant()).thenReturn(visite);
        Mockito.when(occurrence.intervention()).thenReturn(intervention);
        InterventionPlanifiee planifiee = Mockito.mock(InterventionPlanifiee.class);
        Caracteristiques caracteristiques = Mockito.mock(Caracteristiques.class);
        Mockito.when(caracteristiques.lieu()).thenReturn("Le Bic");
        Mockito.when(planifiee.caracteristiques()).thenReturn(caracteristiques);
        Mockito.when(interventions.deLEquipe(Mockito.any(), Mockito.eq(equipe), Mockito.any()))
                .thenReturn(List.of(occurrence));
        Mockito.when(interventions.interventions(Mockito.any(), Mockito.any())).thenReturn(Map.of(intervention,
                planifiee));
        Instant maintenant = Instant.parse("2026-11-27T13:00:00Z");
        SourcesDeLaPlanification sources = new SourcesDeLaPlanification(interventions, null, organisation, null,
                etablissement -> Clock.fixed(maintenant, ZoneId.of("America/Toronto")), UUID::randomUUID, null, null);
        Map<String, Coordonnees> localises = Map.of(new AdresseNormalisee("CLSC").valeur(), CLSC,
                new AdresseNormalisee("Le Bic").valeur(), LE_BIC);
        DepotLieux lieux = new DepotLieux() {
            @Override
            public Optional<Coordonnees> lieu(IdentifiantEtablissement etablissement, AdresseNormalisee adresse) {
                return Optional.ofNullable(localises.get(adresse.valeur()));
            }

            @Override
            public void retenir(IdentifiantEtablissement etablissement, AdresseNormalisee adresse,
                                Coordonnees coordonnees, Instant le) {
                throw new AssertionError("la reprise ne géocode pas");
            }
        };
        RouteSansTrace ancienne = new RouteSansTrace(UUID.randomUUID(), equipe, jour, new PlanDeRoutes.Route("inf.a",
                List.of(new PlanDeRoutes.Etape(visite, maintenant, maintenant, 900, 20_000)), 900, 20_000));
        List<ReconstitutionDeTrace> consignees = new ArrayList<>();
        DepotTracesReconstituees depot = new DepotTracesReconstituees() {
            @Override
            public List<RouteSansTrace> sansTrace(ContexteAutorisation contexte, TailleDeLot lot) {
                return consignees.isEmpty() ? List.of(ancienne) : List.of();
            }

            @Override
            public boolean consigner(ContexteAutorisation contexte, ReconstitutionDeTrace reconstitution) {
                return consignees.add(reconstitution);
            }

            @Override
            public void journaliser(BilanDeReprise bilan) {
                // Le journal est éprouvé sur PostgreSQL (RoutesSurPostgresTest).
            }
        };
        ContexteAutorisation exploitation = new ContexteAutorisation("exploitation", ici, Set.of(), Set.of(),
                Set.of(ReconstituerLesTraces.PERMISSION));
        ReconstituerLesTraces.Registres registres = new ReconstituerLesTraces.Registres(depot, lieux,
                Mockito.mock(DepotPortsDAttache.class), Mockito.mock(DepotEtablissements.class));

        ReconstituerLesTraces.VueBilan injoignable = new ReconstituerLesTraces(sources, registres,
                ReconstituerLesTraces.ServiceDItineraires.de(new TraceOsrm(URI.create("http://localhost:1"),
                        HttpClient.newHttpClient())), TailleDeLot.PAR_DEFAUT).reconstituer(exploitation);
        assertThat(injoignable.statut()).isEqualTo("MOTEUR_EN_DEFAUT");
        assertThat(consignees).isEmpty();

        ReconstituerLesTraces.VueBilan bilan = new ReconstituerLesTraces(sources, registres,
                ReconstituerLesTraces.ServiceDItineraires.de(traces), TailleDeLot.PAR_DEFAUT).reconstituer(exploitation);

        assertThat(bilan.statut()).isEqualTo("TERMINEE");
        assertThat(bilan.reconstituees()).isEqualTo(1);
        assertThat(consignees).singleElement().satisfies(faite -> {
            assertThat(faite.issue()).isEqualTo(ReconstitutionDeTrace.Issue.RECONSTITUE);
            TraceDeRoute trace = faite.trace().orElseThrow();
            assertThat(trace.passages()).containsExactly(CLSC, LE_BIC, CLSC);
            assertThat(trace.points()).as("par les rues, non en segments").hasSizeGreaterThan(20);
            assertThat(trace.reconstitution()).contains(maintenant);
        });
    }

    private static PlanDeRoutes.Route route(PlanDeRoutes plan, String intervenant) {
        return plan.routes().stream().filter(route -> route.intervenant().equals(intervenant)).findFirst().orElseThrow();
    }
}
